package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;

import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;

import static org.junit.Assert.*;

public class EdifyPlaybackActivationTest {
    @Rule public final ActivityTestRule<PlaybackActivity> activity =
            new ActivityTestRule<>(PlaybackActivity.class, false, false);

    @Test public void centerTogglesTheRealEnginePlayIntentWithoutSeeking() {
        PlaybackActivity host = activity.launchActivity(null);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            PlaybackFragment fragment = fragment(host);
            View control = playControl(host, fragment);
            assertTrue(control.requestFocus());
            initialIntent = fragment.getPlayWhenReady();
            initialPosition = fragment.getPositionMs();
            press(control);
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            PlaybackFragment fragment = fragment(host);
            assertEquals(!initialIntent, fragment.getPlayWhenReady());
            press(playControl(host, fragment));
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            PlaybackFragment fragment = fragment(host);
            assertEquals(initialIntent, fragment.getPlayWhenReady());
            assertEquals(initialPosition, fragment.getPositionMs());
        });
    }

    private boolean initialIntent;
    private long initialPosition;

    @Test public void contextActionsRouteLeftToPlayAndHideAboutWhenCommentsIsSelected() {
        PlaybackActivity host = activity.launchActivity(null);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            PlaybackFragment fragment = fragment(host);
            View play = playControl(host, fragment);
            View save = find(fragment, host.getString(R.string.edify_vinyl_save), View.FIND_VIEWS_WITH_TEXT);
            View comments = find(fragment, host.getString(R.string.edify_vinyl_comments), View.FIND_VIEWS_WITH_TEXT);
            View sound = find(fragment, host.getString(com.liskovsoft.smartyoutubetv2.common.R.string.edify_eq), View.FIND_VIEWS_WITH_TEXT);
            View about = find(fragment, host.getString(R.string.edify_vinyl_about), View.FIND_VIEWS_WITH_TEXT);
            assertSame(play, save.focusSearch(View.FOCUS_LEFT));
            assertSame(play, sound.focusSearch(View.FOCUS_LEFT));
            assertSame(comments, save.focusSearch(View.FOCUS_RIGHT));
            assertTrue(about.isShown());
            comments.performClick();
            assertTrue(comments.isSelected());
            assertFalse(about.isShown());
            assertEquals(View.NO_ID, save.getNextFocusUpId());
            comments.performClick();
            assertFalse(comments.isSelected());
            assertTrue(about.isShown());
        });
    }

    private static PlaybackFragment fragment(PlaybackActivity host) {
        PlaybackFragment fragment = (PlaybackFragment) host.getSupportFragmentManager()
                .findFragmentByTag(host.getString(R.string.playback_tag));
        assertNotNull(fragment);
        return fragment;
    }

    private static View playControl(PlaybackActivity host, PlaybackFragment fragment) {
        return find(fragment, host.getString(R.string.edify_vinyl_play), View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
    }

    private static View find(PlaybackFragment fragment, String text, int flags) {
        ArrayList<View> matches = new ArrayList<>();
        fragment.requireView().findViewsWithText(matches, text, flags);
        for (View match : matches) {
            if (match.isShown() && (flags != View.FIND_VIEWS_WITH_TEXT
                    || match instanceof TextView && text.contentEquals(((TextView) match).getText()))) return match;
        }
        throw new AssertionError(text);
    }

    private static void press(View view) {
        view.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER));
        view.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER));
    }
}
