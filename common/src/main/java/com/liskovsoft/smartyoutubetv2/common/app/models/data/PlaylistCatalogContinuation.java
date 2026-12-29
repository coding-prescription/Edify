package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A cursor into the visible catalog at selection time. Tracks are resolved only when needed. */
public final class PlaylistCatalogContinuation {
    public static final class Entry {
        public final long localId;
        public final String remoteId;
        public final String params;

        private Entry(long localId, String remoteId, String params) {
            this.localId = localId;
            this.remoteId = remoteId;
            this.params = params;
        }

        public static Entry local(long id) {
            return new Entry(id, null, null);
        }

        public static Entry account(Video card) {
            String id = card.getPlaylistId();
            // The service exposes some playlist containers as a VL browse endpoint.
            if ((id == null || id.isEmpty()) && card.channelId != null && card.channelId.startsWith("VL")
                    && card.channelId.length() > 2) {
                id = card.channelId.substring(2);
            }
            if (id != null && (id.isEmpty() || id.startsWith("RD"))) id = null;
            return new Entry(0, id, card.playlistParams);
        }

        public boolean isLocal() {
            return localId > 0;
        }
    }

    private final List<Entry> entries;
    private final Integer accountId;
    private final int position;

    private PlaylistCatalogContinuation(List<Entry> entries, int position, Integer accountId) {
        this.entries = entries;
        this.position = position;
        this.accountId = accountId;
    }

    public static PlaylistCatalogContinuation start(List<Entry> entries, int position, Integer accountId) {
        if (position < 0 || position >= entries.size()) return null;
        return new PlaylistCatalogContinuation(Collections.unmodifiableList(new ArrayList<>(entries)), position, accountId);
    }

    public PlaylistCatalogContinuation next() {
        return position + 1 < entries.size()
                ? new PlaylistCatalogContinuation(entries, position + 1, accountId) : null;
    }

    public Entry current() {
        return entries.get(position);
    }

    public boolean acceptsAccount(Integer activeAccount) {
        return accountId != null && accountId.equals(activeAccount);
    }

    public void bindAccountTrack(Video track) {
        if (track != null && track.hasVideo() && current().remoteId != null
                && Objects.equals(current().remoteId, track.getPlaylistId())) {
            track.setCatalogContinuation(this);
        }
    }
}
