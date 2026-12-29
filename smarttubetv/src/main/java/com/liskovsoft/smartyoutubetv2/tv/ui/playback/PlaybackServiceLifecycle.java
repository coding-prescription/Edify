package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

/** Bounds the time an already-running foreground service can wait for playback to return. */
final class PlaybackServiceLifecycle {
    static final long HANDOFF_TIMEOUT_MS = 45_000;
    private static final long NO_DEADLINE = -1;

    enum Action {
        KEEP_PLAYING, WAIT_FOR_PLAYBACK, STOP_PAUSED, STOP_TIMEOUT
    }

    private boolean playWhenReady;
    private long deadlineMs = NO_DEADLINE;

    Action onPlayerState(boolean wantsPlayback, boolean playing, long nowMs) {
        boolean paused = playWhenReady && !wantsPlayback;
        playWhenReady = wantsPlayback;
        if (paused) {
            return Action.STOP_PAUSED;
        }
        if (playing) {
            deadlineMs = NO_DEADLINE;
            return Action.KEEP_PLAYING;
        }
        beginHandoff(nowMs);
        return nowMs >= deadlineMs ? Action.STOP_TIMEOUT : Action.WAIT_FOR_PLAYBACK;
    }

    void onPlaybackTransition(long nowMs) {
        // A replacement player or a scheduled playback pause temporarily reports false.
        playWhenReady = false;
        beginHandoff(nowMs);
    }

    boolean isWaiting() {
        return deadlineMs != NO_DEADLINE;
    }

    long remainingMs(long nowMs) {
        return Math.max(0, deadlineMs - nowMs);
    }

    void reset() {
        playWhenReady = false;
        deadlineMs = NO_DEADLINE;
    }

    private void beginHandoff(long nowMs) {
        if (!isWaiting()) {
            deadlineMs = nowMs + HANDOFF_TIMEOUT_MS;
        }
    }
}
