package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class AtmosphericRefinementTest {
    @Test public void switchRetargetsCurrentPositionAndExposesCheckedSemantics() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        AnimatedBackgroundButton button = new AnimatedBackgroundButton(activity);
        activity.setContentView(button);
        assertEquals(0xff3478f6, AnimatedBackgroundButton.ON);
        button.setChecked(false); button.setChecked(true);
        ValueAnimator animator = ReflectionHelpers.getField(button, "animator");
        animator.setCurrentPlayTime(140);
        float current = ReflectionHelpers.getField(button, "progress");
        assertTrue(current > .3f && current < .7f);
        button.setChecked(false);
        assertEquals(current, (float) ReflectionHelpers.getField(button, "progress"), .001f);
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
        button.onInitializeAccessibilityNodeInfo(info);
        assertTrue(info.isCheckable()); assertFalse(info.isChecked()); info.recycle();
        button.setChecked(true);
        activity.setContentView(new View(activity));
        assertFalse(((ValueAnimator) ReflectionHelpers.getField(button, "animator")).isStarted());
        assertEquals(1, (float) ReflectionHelpers.getField(button, "progress"), 0);
    }

    @Test public void marqueeMaskOnlyAppliesToOverflowingTitleViewport() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FadingMarqueeTitle title = new FadingMarqueeTitle(activity);
        title.setLayoutParams(new android.widget.FrameLayout.LayoutParams(40, 60));
        title.setSingleLine(true); title.setTextSize(23);
        title.setText("Short");
        title.measure(View.MeasureSpec.makeMeasureSpec(40, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(60, View.MeasureSpec.EXACTLY));
        title.layout(0, 0, 40, 60);
        assertFalse(title.needsMask());
        title.setText("An extremely long track title that cannot possibly fit in the title viewport");
        title.measure(View.MeasureSpec.makeMeasureSpec(40, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(60, View.MeasureSpec.EXACTLY));
        title.layout(0, 0, 40, 60);
        assertTrue("line width=" + title.getLayout().getLineWidth(0) + ", viewport=" + title.getWidth(), title.needsMask());
    }

    @Test public void emissionRespondsPromptlyAndEverySurvivorExpiresWithinSixSeconds() {
        VinylDust.Field field = new VinylDust.Field();
        field.retarget(true);
        for (int i = 0; i < 6; i++) field.advance(50);
        assertEquals(1, field.level(), 0);
        assertTrue(field.activeCount() > 0 && field.activeCount() < 100);
        field.retarget(false);
        for (int i = 0; i < 6; i++) field.advance(50);
        assertEquals(0, field.level(), 0);
        assertTrue(field.activeCount() > 0);
        for (int i = 0; i < 110; i++) field.advance(50);
        assertFalse(field.hasWork()); assertEquals(0, field.activeCount());
    }
}
