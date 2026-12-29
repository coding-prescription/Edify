package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites;

public final class EdifySpeedLock {
    private static final String FILE = "edify_playback_controls";
    private static final String KEY = "speed_locked";

    private EdifySpeedLock() {}

    public static boolean isLocked(Context context) {
        return context != null && LocalFavorites.isEnabled(context)
                && context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false);
    }

    public static void setLocked(Context context, boolean locked) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, locked).apply();
    }
}
