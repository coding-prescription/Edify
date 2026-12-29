package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.animation.ValueAnimator;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;

import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class EdifyMotionLifecycleTest {
    @Rule public final ActivityTestRule<BrowseActivity> activity =
            new ActivityTestRule<>(BrowseActivity.class, false, false);

    @Test public void waveformResumesAndStopsWhenHiddenOrDetached() {
        assumeTrue(Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
        BrowseActivity host = activity.launchActivity(null);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            FrameLayout root = host.findViewById(android.R.id.content);
            EdifyWaveform waveform = new EdifyWaveform(host, Color.WHITE);
            root.addView(waveform, new FrameLayout.LayoutParams(28, 32));
            waveform.layout(0, 0, 28, 32);
            assertFalse(waveform.isMoving());
            waveform.setMoving(true);
            waveform.setMoving(true);
            assertTrue(waveform.isMoving());
            waveform.setMoving(false);
            assertFalse(waveform.isMoving());
            waveform.setMoving(true);
            waveform.setVisibility(View.INVISIBLE);
            assertFalse(waveform.isMoving());
            waveform.setVisibility(View.VISIBLE);
            assertTrue(waveform.isMoving());
            root.removeView(waveform);
            assertFalse(waveform.isMoving());
        });
    }

    @Test public void clearingRecycledFocusResetsOpacity() {
        BrowseActivity host = activity.launchActivity(null);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            EdifyFocusTransition focus = new EdifyFocusTransition(new View(host));
            focus.reset(true);
            assertEquals(1f, focus.opacity(), 0f);
            focus.reset(false);
            assertEquals(0f, focus.opacity(), 0f);
        });
    }
}
