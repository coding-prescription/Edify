package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.view.KeyEvent;
import android.view.View;

public final class EdifySpeedGesture implements View.OnKeyListener {
    private final View button;
    private final Runnable toggleLock;
    private int held = KeyEvent.KEYCODE_UNKNOWN;
    private boolean completed;
    private final Runnable timeout = this::completeHold;

    public EdifySpeedGesture(View button, Runnable toggleLock) {
        this.button = button;
        this.toggleLock = toggleLock;
        button.setOnKeyListener(this);
        button.setOnFocusChangeListener((view, focused) -> {
            if (!focused) cancel();
        });
    }

    @Override public boolean onKey(View view, int key, KeyEvent event) {
        if (key != KeyEvent.KEYCODE_DPAD_CENTER && key != KeyEvent.KEYCODE_ENTER
                && key != KeyEvent.KEYCODE_NUMPAD_ENTER && key != KeyEvent.KEYCODE_BUTTON_A) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && held == KeyEvent.KEYCODE_UNKNOWN) {
            held = key;
            button.postDelayed(timeout, 1000);
        } else if (event.getAction() == KeyEvent.ACTION_UP && key == held) {
            if (!event.isCanceled() && event.getEventTime() - event.getDownTime() >= 1000) completeHold();
            boolean click = !completed && !event.isCanceled() && button.hasFocus();
            cancel();
            if (click) button.performClick();
        }
        return true;
    }

    private void completeHold() {
        if (held == KeyEvent.KEYCODE_UNKNOWN || completed || !button.hasFocus() || !button.isShown()) return;
        completed = true;
        toggleLock.run();
    }

    public void cancel() {
        button.removeCallbacks(timeout);
        held = KeyEvent.KEYCODE_UNKNOWN;
        completed = false;
    }
}
