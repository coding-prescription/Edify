package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class EdifyPlaylistCatalog {
    private EdifyPlaylistCatalog() {}

    public static boolean isBuiltIn(String id) {
        return "LL".equals(id) || "VLLL".equals(id) || "LM".equals(id) || "VLLM".equals(id)
                || "FEmusic_liked_videos".equals(id) || isWatchLater(id);
    }

    public static boolean isWatchLater(String id) {
        return "WL".equals(id) || "VLWL".equals(id);
    }

    public static String accountIdentity(Video item) {
        if (item.playlistId != null) return item.playlistId;
        if (item.channelId != null) return item.channelId + ":" + item.playlistParams;
        return item.getReloadPageKey();
    }

    public static List<LocalPlaylists.Entry> localOrder(List<LocalPlaylists.Entry> entries, LocalFavorites.SortOrder order) {
        List<LocalPlaylists.Entry> sorted = new ArrayList<>(entries);
        if (order == LocalFavorites.SortOrder.ALPHABETICAL) {
            Collator collator = collator();
            Collections.sort(sorted, (a, b) -> {
                int compared = collator.compare(a.name, b.name);
                return compared == 0 ? Long.compare(a.id, b.id) : compared;
            });
        } else {
            Comparator<LocalPlaylists.Entry> byDate = (a, b) -> Long.compare(a.createdAt, b.createdAt);
            if (order == LocalFavorites.SortOrder.NEWEST) byDate = Collections.reverseOrder(byDate);
            final Comparator<LocalPlaylists.Entry> primary = byDate;
            Collections.sort(sorted, (a, b) -> {
                int compared = primary.compare(a, b);
                return compared == 0 ? Long.compare(a.id, b.id) : compared;
            });
        }
        return sorted;
    }

    public static List<Video> accountOrder(List<Video> entries, LocalFavorites.SortOrder order) {
        List<Video> sorted = new ArrayList<>(entries);
        // The account endpoint does not supply playlist creation dates.
        if (order == LocalFavorites.SortOrder.OLDEST) {
            Collections.reverse(sorted);
        } else if (order == LocalFavorites.SortOrder.ALPHABETICAL) {
            Collator collator = collator();
            Collections.sort(sorted, (a, b) -> {
                int compared = collator.compare(orEmpty(a.getTitle()), orEmpty(b.getTitle()));
                return compared == 0 ? orEmpty(accountIdentity(a)).compareTo(orEmpty(accountIdentity(b))) : compared;
            });
        }
        return sorted;
    }

    private static String orEmpty(String value) {
        return value != null ? value : "";
    }

    private static Collator collator() {
        Collator collator = Collator.getInstance();
        collator.setStrength(Collator.SECONDARY);
        return collator;
    }
}
