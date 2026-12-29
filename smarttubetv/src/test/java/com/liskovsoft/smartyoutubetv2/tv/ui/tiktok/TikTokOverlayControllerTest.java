package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.app.Activity;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE, application = android.app.Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class TikTokOverlayControllerTest {
    @Test
    public void confirmedPlaybackHidesAfterFourSecondsAndFirstRemoteGestureOnlyReveals() {
        Fixture f = new Fixture();
        advance(8000);
        assertTrue(f.controls.isVisible());
        f.controls.confirmedPlayback();
        advance(3999);
        assertTrue(f.controls.isVisible());
        advance(1);
        assertFalse(f.controls.isVisible());
        assertTrue(f.root.isFocused());
        assertSame(f.video, f.root.getChildAt(0));
        assertEquals(ViewGroup.FOCUS_BLOCK_DESCENDANTS, f.dock.getDescendantFocusability());
        f.controls.confirmedPlayback();
        assertFalse(f.controls.isVisible());
        for (int key : new int[] {KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER}) {
            long down = SystemClock.uptimeMillis();
            assertTrue(f.controls.key(event(down, KeyEvent.ACTION_DOWN, key, 0)));
            assertTrue(f.controls.isVisible());
            assertTrue(f.play.hasFocus());
            assertTrue(f.controls.key(event(down, KeyEvent.ACTION_DOWN, key, 2)));
            assertTrue(f.controls.key(event(down, KeyEvent.ACTION_UP, key, 0)));
            assertFalse(f.controls.key(event(down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)));
            advance(4000);
            assertFalse(f.controls.isVisible());
        }
        assertSame(f.video, f.root.getChildAt(0));
        assertEquals(300, TikTokOverlayController.TRANSITION_MS);
    }

    @Test
    public void holdsAndModalFocusSuspendIdleAndResetCancelsAnInterruptedTransition() {
        Fixture f = new Fixture();
        f.controls.confirmedPlayback();
        f.controls.setBlocked(true);
        advance(6000);
        assertTrue(f.controls.isVisible());
        f.controls.setBlocked(false);
        f.controls.windowFocused(false);
        advance(6000);
        assertTrue(f.controls.isVisible());
        f.controls.windowFocused(true);
        long down = SystemClock.uptimeMillis();
        assertFalse(f.controls.key(event(down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0)));
        advance(6000);
        assertTrue(f.controls.isVisible());
        assertFalse(f.controls.key(event(down, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0)));
        advance(4000);
        assertFalse(f.controls.isVisible());
        f.controls.interaction(); // Reverse immediately, while the hide animation is still running.
        f.controls.reset();
        advance(9000);
        for (View view : new View[] {f.header, f.dock, f.panel}) {
            assertEquals(View.VISIBLE, view.getVisibility());
            assertEquals(0, view.getTranslationX(), 0);
            assertEquals(0, view.getTranslationY(), 0);
            assertEquals(1, view.getAlpha(), 0);
        }
    }

    @Test
    public void viewportFillsPortraitAndLandscapeWithoutMeasuringAgainstTheDock() {
        Fixture f = new Fixture();
        f.root.setOverlays(f.dock, f.panel);
        for (int[] size : new int[][] {{640, 360}, {360, 640}}) {
            f.root.measure(View.MeasureSpec.makeMeasureSpec(size[0], View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(size[1], View.MeasureSpec.EXACTLY));
            assertEquals(size[0], f.video.getMeasuredWidth());
            assertEquals(size[1], f.video.getMeasuredHeight());
            assertEquals(Math.round(size[0] * .86f), f.dock.getMeasuredWidth());
        }
    }

    @Test
    public void contextEntersFromAndExitsToTheRight() {
        Fixture f = new Fixture();
        TikTokContextMotion motion = new TikTokContextMotion(f.panel);
        int width = f.panel.getRootView().getWidth();
        f.panel.layout(420, 0, 610, 100);
        motion.move(true, true);
        float start = f.panel.getTranslationX();
        int[] position = new int[2];
        f.panel.getLocationInWindow(position);
        assertTrue(position[0] > width);
        assertEquals(0, f.panel.getAlpha(), 0);
        advance(620);
        assertEquals(0, f.panel.getTranslationX(), .1f);
        assertEquals(1, f.panel.getAlpha(), .01f);
        motion.move(false, false);
        advance(620);
        assertEquals(start, f.panel.getTranslationX(), .1f);
        assertEquals(0, f.panel.getAlpha(), .01f);
        assertEquals(View.INVISIBLE, f.panel.getVisibility());
        assertEquals(500, TikTokContextMotion.DURATION_MS);
        assertEquals(300, TikTokOverlayController.TRANSITION_MS);
    }

    @Test
    public void interruptingExitReversesFromItsCurrentPositionAndOpacity() {
        Fixture f = new Fixture();
        TikTokContextMotion motion = new TikTokContextMotion(f.panel);
        f.panel.layout(420, 0, 610, 100);
        f.panel.setTranslationX(24);
        f.panel.setAlpha(.55f);
        motion.move(true, false);
        assertEquals(24, f.panel.getTranslationX(), .1f);
        assertEquals(.55f, f.panel.getAlpha(), .01f);
        advance(620);
        assertEquals(0, f.panel.getTranslationX(), .1f);
        assertEquals(1, f.panel.getAlpha(), .01f);
    }

    private static KeyEvent event(long down, int action, int key, int repeat) {
        return new KeyEvent(down, SystemClock.uptimeMillis(), action, key, repeat);
    }

    private static void advance(long milliseconds) {
        shadowOf(Looper.getMainLooper()).idleFor(milliseconds, TimeUnit.MILLISECONDS);
    }

    private static final class Fixture {
        final Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        final TikTokPlayerLayout root = new TikTokPlayerLayout(activity);
        final View video = new View(activity);
        final FrameLayout header = new FrameLayout(activity);
        final FrameLayout dock = new FrameLayout(activity);
        final FrameLayout panel = new FrameLayout(activity);
        final Button play = new Button(activity);
        final TikTokOverlayController controls = new TikTokOverlayController(root, play, header, dock, panel);

        Fixture() {
            root.addView(video, new FrameLayout.LayoutParams(-1, -1));
            root.addView(header, new FrameLayout.LayoutParams(-2, -2));
            root.addView(dock, new FrameLayout.LayoutParams(-2, -2));
            root.addView(panel, new FrameLayout.LayoutParams(-2, -2));
            dock.addView(play);
            activity.setContentView(root);
            shadowOf(Looper.getMainLooper()).idle();
            play.setFocusableInTouchMode(true);
            assertTrue(play.requestFocus());
        }
    }
}
