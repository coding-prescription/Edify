package com.google.android.exoplayer2.util;

import android.os.SystemClock;

/** Logging for the Edify background audio diagnostic build. */
public final class EdifyAudioLog {
  public static final String TAG = "EDIFY_AUDIO";
  public static final long SAMPLE_INTERVAL_MS = 2_000;

  private EdifyAudioLog() {}

  public static int id(Object instance) {
    return System.identityHashCode(instance);
  }

  /** Per-event limiter for failures that can recur during retries. */
  public static final class ErrorLimiter {
    private long nextLogMs;

    public synchronized boolean shouldLog() {
      long now = SystemClock.elapsedRealtime();
      if (now < nextLogMs) {
        return false;
      }
      nextLogMs = now + SAMPLE_INTERVAL_MS;
      return true;
    }
  }
}
