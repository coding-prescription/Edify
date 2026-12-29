package com.liskovsoft.smartyoutubetv2.common.utils;

import android.os.SystemClock;
import android.util.Log;

/** Monotonic timestamps only. Never log user data or exception details. */
public final class EdifyStartup {
    public static final String LAUNCH = "edify.launch.root";
    private static volatile long applicationStart;
    private static volatile boolean enabled;

    private EdifyStartup() {}

    public static void enable(boolean edify) { enabled = edify; }

    public static void begin(boolean edify) {
        enabled = edify;
        if (!enabled) return;
        applicationStart = SystemClock.elapsedRealtime();
        mark("application_start");
    }

    public static long now() { return enabled ? SystemClock.elapsedRealtime() : 0; }

    public static void mark(String event) { at(event, now(), 0); }

    public static void end(String event, long start) { at(event, now(), start); }

    public static void at(String event, long now, long start) {
        if (!enabled) return;
        long app = applicationStart;
        Log.i("EDIFY_STARTUP", event + " elapsed_ms=" + now
                + (app == 0 ? "" : " app_ms=" + (now - app))
                + (start == 0 ? "" : " duration_ms=" + (now - start)));
    }
}
