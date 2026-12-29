package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.content.SharedPreferences;

/** Optional endpoints, in seconds, keyed by the canonical inbox post ID. */
final class TikTokLoopPreferences {
    private final SharedPreferences preferences;

    TikTokLoopPreferences(Context context) {
        preferences = context.getSharedPreferences("edify_tiktok_loop_endpoints", Context.MODE_PRIVATE);
    }

    double get(String postId) {
        return Double.longBitsToDouble(preferences.getLong(postId, 0));
    }

    boolean isEnabled(String postId) {
        return preferences.getBoolean("enabled:" + postId, true);
    }

    void setEnabled(String postId, boolean enabled) {
        preferences.edit().putBoolean("enabled:" + postId, enabled).apply();
    }

    double effectiveEndpoint(String postId, double endpoint) {
        return isEnabled(postId) ? endpoint : 0;
    }

    void set(String postId, double seconds) {
        SharedPreferences.Editor editor = preferences.edit();
        if (seconds >= TikTokLoopClock.MINIMUM_SECONDS && !Double.isInfinite(seconds)) {
            editor.putLong(postId, Double.doubleToLongBits(seconds));
        } else {
            editor.remove(postId);
        }
        editor.apply();
    }
}
