package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

/** A terminal request for this playback fragment, independent of player state transitions. */
final class PlaybackDismissal {
    private boolean requested;

    boolean isRequested() {
        return requested;
    }

    boolean dismiss(Runnable silence, Runnable release, Runnable finish) {
        if (requested) return false;
        requested = true;
        silence.run();
        release.run();
        finish.run();
        return true;
    }
}
