package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.view.View;
import android.view.ViewTreeObserver;

/** One explicit compact-button entry. Layout/window restoration may precede eligibility. */
final class PlaybackEntryFocus implements ViewTreeObserver.OnPreDrawListener {
    private final View target;
    private boolean pending;

    PlaybackEntryFocus(View playPause) { target = playPause; }

    void arm() {
        if (pending) return;
        pending = true;
        target.getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override public boolean onPreDraw() {
        if (pending && target.hasWindowFocus() && target.isAttachedToWindow()
                && target.isShown() && target.isFocusable() && target.requestFocus()) cancel();
        return true;
    }

    void cancel() {
        if (pending && target.getViewTreeObserver().isAlive())
            target.getViewTreeObserver().removeOnPreDrawListener(this);
        pending = false;
    }
}
