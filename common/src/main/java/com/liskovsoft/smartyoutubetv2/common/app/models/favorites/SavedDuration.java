package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fill missing saved metadata without changing membership, selection order or known durations. */
public final class SavedDuration {
    private static final Pattern BADGE_TIME = Pattern.compile("(?:(\\d{1,4}):)?(\\d{1,4}):([0-5]\\d)");

    private SavedDuration() {}

    public static boolean matchesMetadata(Video video, MediaItemMetadata metadata) {
        return video != null && metadata != null && video.videoId != null
                && !video.isLive && !video.isUpcoming && !metadata.isLive() && !metadata.isUpcoming()
                && video.videoId.equals(metadata.getVideoId());
    }

    static long forStorage(Video video) {
        if (video.isLive || video.isUpcoming) return -1;
        long duration = video.getDurationMs();
        if (isFinite(duration)) return duration;
        if (video.badge == null) return -1;
        Matcher time = BADGE_TIME.matcher(video.badge);
        if (!time.matches()) return -1;
        String hours = time.group(1);
        int minutes = Integer.parseInt(time.group(2));
        if (hours != null && minutes >= 60) return -1;
        return (hours == null ? 0 : Long.parseLong(hours) * 3600_000)
                + minutes * 60_000L + Integer.parseInt(time.group(3)) * 1000L;
    }

    public static boolean isFinite(long duration) {
        return duration > 0 && duration != Long.MAX_VALUE;
    }

    public static void repair(Context context, String videoId, long duration) {
        if (LocalFavorites.present(videoId) == null || !isFinite(duration)) return;
        LocalFavorites.get(context).repairDuration(videoId, duration);
        LocalPlaylists.get(context).repairDuration(videoId, duration);
        RecentSearchHistory.get(context).repairDuration(videoId, duration);
    }

    static int fillMissing(SQLiteDatabase db, String table, String videoId, long duration) {
        if (!isFinite(duration)) return 0;
        ContentValues values = new ContentValues();
        values.put("duration_ms", duration);
        return db.update(table, values,
                "video_id=? AND (duration_ms IS NULL OR duration_ms<=0 OR duration_ms=?)",
                new String[]{videoId, Long.toString(Long.MAX_VALUE)});
    }
}
