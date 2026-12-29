package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.app.Activity;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.widget.Button;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.time.Duration;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
public class EdifySpeedGestureTest {
    @Test public void edifyLockPersistsAcrossContextWrappers() {
        android.content.Context app = org.robolectric.RuntimeEnvironment.application;
        android.content.Context edify = new android.content.ContextWrapper(app) {
            @Override public String getPackageName() { return "org.smarttube.beta"; }
        };
        com.liskovsoft.smartyoutubetv2.common.prefs.EdifySpeedLock.setLocked(edify, true);
        try {
            assertTrue(com.liskovsoft.smartyoutubetv2.common.prefs.EdifySpeedLock.isLocked(
                    new android.content.ContextWrapper(edify)));
            com.liskovsoft.smartyoutubetv2.common.prefs.EdifySpeedLock.setLocked(edify, false);
            assertFalse(com.liskovsoft.smartyoutubetv2.common.prefs.EdifySpeedLock.isLocked(edify));
        } finally {
            com.liskovsoft.smartyoutubetv2.common.prefs.EdifySpeedLock.setLocked(edify, false);
        }
    }

    @Test public void shortPressAndTwoHoldsDispatchExactlyOncePerGesture() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Button button = new Button(activity);
        activity.setContentView(button);
        button.setFocusableInTouchMode(true);
        assertTrue(button.requestFocus());
        int[] actions = new int[2];
        button.setOnClickListener(v -> actions[0]++);
        EdifySpeedGesture gesture = new EdifySpeedGesture(button, () -> actions[1]++);

        long down = SystemClock.uptimeMillis();
        send(gesture, button, down, down, KeyEvent.ACTION_DOWN, 0);
        send(gesture, button, down, down + 50, KeyEvent.ACTION_UP, 0);
        assertEquals(1, actions[0]);

        for (int i = 0; i < 2; i++) {
            down = SystemClock.uptimeMillis();
            send(gesture, button, down, down, KeyEvent.ACTION_DOWN, 0);
            send(gesture, button, down, down + 500, KeyEvent.ACTION_DOWN, 1);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100));
            send(gesture, button, down, down + 1100, KeyEvent.ACTION_UP, 0);
            assertEquals(i + 1, actions[1]);
            assertEquals(1, actions[0]);
            assertTrue(button.isFocusable());
        }

        down = SystemClock.uptimeMillis();
        send(gesture, button, down, down, KeyEvent.ACTION_DOWN, 0);
        gesture.cancel();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100));
        send(gesture, button, down, down + 1100, KeyEvent.ACTION_UP, 0);
        assertArrayEquals(new int[]{1, 2}, actions);
    }

    private static void send(EdifySpeedGesture gesture, Button button, long down, long time, int action, int repeat) {
        int center = KeyEvent.KEYCODE_DPAD_CENTER;
        assertTrue(gesture.onKey(button, center, new KeyEvent(down, time, action, center, repeat)));
    }
}
