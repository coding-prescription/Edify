package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Safe, metadata-only artwork references shared by Edify's saved collections. */
public final class SavedArtwork {
    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");

    private SavedArtwork() {}

    static String forStorage(Video video) {
        String displayed = LocalFavorites.safeThumbnail(video.getCardImageUrl());
        return displayed != null ? displayed : LocalFavorites.safeThumbnail(video.cardImageUrl);
    }

    public static List<String> candidates(String id, String stored, String verified) {
        List<String> urls = new ArrayList<>(4);
        add(urls, LocalFavorites.safeThumbnail(stored));
        add(urls, LocalFavorites.safeThumbnail(verified));
        if (id != null && VIDEO_ID.matcher(id).matches()) {
            String base = "https://i.ytimg.com/vi/" + id + "/";
            add(urls, base + "mqdefault.jpg");
            add(urls, base + "hqdefault.jpg");
        }
        return urls;
    }

    private static void add(List<String> urls, String url) {
        if (url != null && !urls.contains(url)) urls.add(url);
    }

    public static void repair(Context context, String id, String expected, String replacement) {
        String safe = LocalFavorites.safeThumbnail(replacement);
        if (safe == null || safe.equals(expected) || id == null) return;
        Context app = context.getApplicationContext();
        io.reactivex.schedulers.Schedulers.io().scheduleDirect(() -> {
            if (app.getDatabasePath(LocalFavorites.DATABASE).exists()) LocalFavorites.get(app).repairArtwork(id, expected, safe);
            if (app.getDatabasePath(LocalPlaylists.DATABASE).exists()) LocalPlaylists.get(app).repairArtwork(id, expected, safe);
            if (app.getDatabasePath(RecentSearchHistory.DATABASE).exists()) RecentSearchHistory.get(app).repairArtwork(id, expected, safe);
        });
    }

    static int replace(SQLiteDatabase db, String table, String id, String expected, String replacement) {
        ContentValues values = new ContentValues();
        values.put("thumbnail", replacement);
        String where = expected == null ? "video_id=? AND thumbnail IS NULL" : "video_id=? AND thumbnail=?";
        String[] args = expected == null ? new String[]{id} : new String[]{id, expected};
        return db.update(table, values, where, args);
    }
}
