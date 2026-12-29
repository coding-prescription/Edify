package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import java.util.Objects;

/** Tracks consecutive PO Token failures across replacements of the same media source. */
final class SabrPoTokenRecovery {
    private static final long MIN_PROGRESS_MS = 10_000;

    enum Action {
        IGNORE_DUPLICATE, REFRESH, SWITCH_CLIENT, STOP
    }

    private String videoId;
    private long resumePositionMs;
    private int attempts;
    private boolean sourceHandled;

    void onSourceChanged(String videoId) {
        if (!Objects.equals(this.videoId, videoId)) {
            attempts = 0;
            resumePositionMs = 0;
        }
        this.videoId = videoId;
        sourceHandled = false;
    }

    boolean isSourceHandled() {
        return sourceHandled;
    }

    long getResumePositionMs() {
        return resumePositionMs;
    }

    Action onFailure(long positionMs) {
        if (sourceHandled) {
            return Action.IGNORE_DUPLICATE;
        }
        sourceHandled = true;
        if (positionMs - resumePositionMs >= MIN_PROGRESS_MS) {
            attempts = 0;
        }
        resumePositionMs = Math.max(positionMs, resumePositionMs);

        switch (attempts) {
            case 0:
                attempts++;
                return Action.REFRESH;
            case 1:
                attempts++;
                return Action.SWITCH_CLIENT;
            default:
                return Action.STOP;
        }
    }
}
