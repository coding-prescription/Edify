package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Assembles a playlist without relying on page-local item indexes or autoplay suggestions. */
final class FinitePlaylistLoader {
    private static final int MAX_PAGES = 32;
    private static final int MAX_ENTRIES = 1_000;

    interface Source {
        MediaItemMetadata fromStart();
        MediaGroup nextPage(MediaGroup page);
    }

    interface Cancellation {
        boolean isCancelled();
    }

    interface Diagnostics {
        void log(String message);
    }

    /** One visit to a playlist. Returning to the same ID starts a different request. */
    static final class Request {
        private final String playlistId;

        Request(String playlistId) {
            this.playlistId = playlistId;
        }

        boolean matches(String activePlaylistId) {
            return playlistId.equals(activePlaylistId);
        }

        boolean isCurrent(Request active, String activePlaylistId) {
            return this == active && matches(activePlaylistId);
        }
    }

    static FinitePlaybackQueue load(String playlistId, MediaItemMetadata initial, Source source,
                                    Cancellation cancellation, Diagnostics diagnostics) {
        if (cancellation.isCancelled()) return null;
        int declared = declaredCount(playlistId, initial);
        if (declared > MAX_ENTRIES) return reject(diagnostics, -1, declared, 0, null, false, "entry_limit");
        if (declared == 0 || declared == 1) {
            return reject(diagnostics, -1, declared, 0, null, false, "too_few_entries");
        }

        Row row = findRow(playlistId, initial, declared, diagnostics);
        boolean seeded = startsAtFirst(initial, row);
        if (row == null || (!isComplete(row.group, declared, row.group.getMediaItems().size(), seeded) && !seeded)) {
            if (cancellation.isCancelled()) return null;
            try {
                initial = source.fromStart();
            } catch (RuntimeException error) {
                return reject(diagnostics, -1, declared, 0, null, false, "seed_request_failed");
            }
            int fromStartCount = declaredCount(playlistId, initial);
            if (declared >= 0 && fromStartCount >= 0 && declared != fromStartCount) {
                return reject(diagnostics, -1, fromStartCount, 0, null, false, "count_changed");
            }
            if (fromStartCount >= 0) declared = fromStartCount;
            if (declared > MAX_ENTRIES) return reject(diagnostics, -1, declared, 0, null, false, "entry_limit");
            row = findRow(playlistId, initial, declared, diagnostics);
            // The request explicitly selected index zero. Reject a response that reports a different start.
            PlaylistInfo info = initial == null ? null : initial.getPlaylistInfo();
            seeded = row != null && (info == null || info.getCurrentIndex() <= 0)
                    && (initial.getVideoId() == null
                    || initial.getVideoId().equals(row.group.getMediaItems().get(0).getVideoId()));
        }
        if (row == null) return reject(diagnostics, -1, declared, 0, null, false, "no_matching_row");
        if (cancellation.isCancelled()) return null;

        List<MediaItem> entries = new ArrayList<>();
        Set<String> visitedCursors = new HashSet<>();
        MediaGroup page = row.group;
        for (int pages = 1; pages <= MAX_PAGES && !cancellation.isCancelled(); pages++) {
            if (page == null) return reject(diagnostics, row.index, declared, entries.size(), null, false, "missing_page");
            List<MediaItem> items = page.getMediaItems();
            if (!hasMembership(playlistId, items)) {
                return reject(diagnostics, row.index, declared, entries.size(), page, false, "invalid_page_membership");
            }
            int count = entries.size() + items.size();
            if (count > MAX_ENTRIES || (declared >= 0 && count > declared)) {
                return reject(diagnostics, row.index, declared, count, page, true, "count_exceeded");
            }
            entries.addAll(items);
            if (isComplete(page, declared, count, seeded)) {
                if (count < 2) return reject(diagnostics, row.index, declared, count, page, true, "too_few_entries");
                report(diagnostics, row.index, declared, count, page, true, "verified", "complete");
                return new FinitePlaybackQueue(playlistId, entries);
            }
            String cursor = page.getForwardPageKey();
            if (!seeded || cursor == null) {
                return reject(diagnostics, row.index, declared, count, page, true, "incomplete");
            }
            if (!visitedCursors.add(cursor)) {
                return reject(diagnostics, row.index, declared, count, page, true, "repeated_cursor");
            }
            if (pages == MAX_PAGES) {
                return reject(diagnostics, row.index, declared, count, page, true, "page_limit");
            }
            report(diagnostics, row.index, declared, count, page, true, "pending", "forward_page");
            if (cancellation.isCancelled()) return null;
            try {
                MediaGroup next = source.nextPage(page);
                if (next == null) return reject(diagnostics, row.index, declared, count, page, true, "missing_page");
                page = next;
            } catch (RuntimeException error) {
                return reject(diagnostics, row.index, declared, count, page, true, "page_request_failed");
            }
        }
        return null;
    }

    private static int declaredCount(String playlistId, MediaItemMetadata metadata) {
        PlaylistInfo info = metadata == null ? null : metadata.getPlaylistInfo();
        return info != null && playlistId.equals(info.getPlaylistId()) ? info.getSize() : -1;
    }

    private static Row findRow(String playlistId, MediaItemMetadata metadata, int declared, Diagnostics diagnostics) {
        if (metadata == null || metadata.getSuggestions() == null) return null;
        PlaylistInfo info = metadata.getPlaylistInfo();
        if (info != null && info.getPlaylistId() != null && !playlistId.equals(info.getPlaylistId())) {
            reject(diagnostics, -1, declared, 0, null, false, "conflicting_playlist_id");
            return null;
        }

        Row partial = null;
        List<MediaGroup> rows = metadata.getSuggestions();
        for (int i = 0; i < rows.size(); i++) {
            MediaGroup row = rows.get(i);
            List<MediaItem> items = row == null ? null : row.getMediaItems();
            if (!hasMembership(playlistId, items)) {
                report(diagnostics, i, declared, items == null ? 0 : items.size(), row, false, "skipped", "row_membership");
                continue;
            }
            Row candidate = new Row(row, i);
            if (isComplete(row, declared, items.size(), startsAtFirst(metadata, candidate))) return candidate;
            if (partial == null || (partial.group.getForwardPageKey() == null && row.getForwardPageKey() != null)) {
                partial = candidate;
            }
        }
        return partial;
    }

    private static boolean startsAtFirst(MediaItemMetadata metadata, Row row) {
        if (row == null || metadata.getPlaylistInfo() == null || metadata.getPlaylistInfo().getCurrentIndex() != 0) {
            return false;
        }
        String id = metadata.getVideoId();
        return id != null && id.equals(row.group.getMediaItems().get(0).getVideoId());
    }

    private static boolean hasMembership(String playlistId, List<MediaItem> items) {
        if (items == null || items.isEmpty()) return false;
        for (MediaItem item : items) {
            if (item == null || item.getVideoId() == null || item.getVideoId().isEmpty()
                    || !playlistId.equals(item.getPlaylistId())) return false;
        }
        return true;
    }

    private static boolean isComplete(MediaGroup page, int declared, int retrieved, boolean seeded) {
        boolean terminal = page.getForwardPageKey() == null
                && (page.getNextPageKey() == null || page.hasReloadContinuation());
        return terminal && (declared >= 0 ? retrieved == declared : seeded);
    }

    private static FinitePlaybackQueue reject(Diagnostics log, int row, int declared, int retrieved,
                                             MediaGroup page, boolean membership, String reason) {
        report(log, row, declared, retrieved, page, membership, "rejected", reason);
        return null;
    }

    private static void report(Diagnostics log, int row, int declared, int retrieved, MediaGroup page,
                               boolean membership, String result, String reason) {
        String continuation = "none";
        if (page != null && page.getForwardPageKey() != null) {
            continuation = "forward";
        } else if (page != null && page.hasReloadContinuation()) {
            continuation = "reload";
        } else if (page != null && page.getNextPageKey() != null) {
            continuation = "unknown";
        }
        log.log("row=" + row + " declared=" + declared + " retrieved=" + retrieved
                + " continuation=" + continuation + " membership=" + membership
                + " eligibility=" + result + " reason=" + reason);
    }

    private static final class Row {
        final MediaGroup group;
        final int index;

        Row(MediaGroup group, int index) {
            this.group = group;
            this.index = index;
        }
    }
}
