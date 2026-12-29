package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class EdifySectionAtmosphereTest {
    @Test public void dustReceivesLightAcrossTheLowerViewportAndFadesAtWrap() {
        assertTrue(EdifySectionAtmosphere.illumination(.25f, .65f) > .6f);
        assertTrue(EdifySectionAtmosphere.illumination(.75f, .65f) > .6f);
        assertEquals(0, EdifySectionAtmosphere.illumination(.5f, 1), 0);
        assertEquals(0, EdifySectionAtmosphere.illumination(.5f, 0), 0);
    }

    @Test public void motesDriftDownwardAndWrapContinuouslyInsideViewport() {
        float x = .999f, y = .99f;
        for (int i = 0; i < 2000; i++) {
            float next = EdifySectionAtmosphere.driftY(y, .8f, .1f);
            float dy = (next - y + 1) % 1;
            assertTrue(dy > 0 && dy <= .00151f);
            x = EdifySectionAtmosphere.driftX(x, y, 2, .1f);
            assertTrue(x >= 0 && x < 1 && next >= 0 && next < 1);
            y = next;
        }
    }

    @Test public void explicitPlayEntryIsConsumedOnlyOnce() {
        EdifyForegroundHeader.requestPlaybackEntry();
        assertTrue(EdifyForegroundHeader.consumePlaybackEntry());
        assertFalse(EdifyForegroundHeader.consumePlaybackEntry());
    }

    @Test public void normalStartupDoesNotInitializeSectionDecoration() {
        BrowseFragment fragment = new BrowseFragment();
        ReflectionHelpers.callInstanceMethod(fragment, "refreshNavigation",
                ReflectionHelpers.ClassParameter.from(int.class, 0));
        assertNull(ReflectionHelpers.getField(fragment, "mAtmosphere"));
        fragment.onNavigationTabFocused(EdifyHorizontalNavigation.SEARCH);
        assertNull(ReflectionHelpers.getField(fragment, "mAtmosphere"));
    }

    @Test public void tabFocusCannotChangeCommittedBackground() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        EdifySectionAtmosphere layer = new EdifySectionAtmosphere(activity);
        BrowseFragment fragment = new BrowseFragment();
        ReflectionHelpers.setField(fragment, "mAtmosphere", layer);
        fragment.onNavigationTabFocused(3);
        assertEquals(0, (int) ReflectionHelpers.getField(layer, "destination"));
        assertNull(ReflectionHelpers.getField(layer, "search"));
        layer.select(EdifySectionAtmosphere.TIKTOK);
        fragment.onNavigationTabFocused(EdifyHorizontalNavigation.SEARCH);
        assertEquals(2, (int) ReflectionHelpers.getField(layer, "destination"));
        layer.close();
    }

    @Test public void rapidSectionChangesRetargetBothCurrentOpacities() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        EdifySectionAtmosphere layer = new EdifySectionAtmosphere(activity);
        layer.select(EdifySectionAtmosphere.TIKTOK);
        ValueAnimator first = ReflectionHelpers.getField(layer, "transition");
        first.setCurrentPlayTime(210);
        float value = ReflectionHelpers.getField(layer, "tikTokAlpha");
        assertTrue(value > .3f && value < .7f);
        layer.select(EdifySectionAtmosphere.SEARCH);
        assertEquals(value, (float) ReflectionHelpers.getField(layer, "tikTokAlpha"), .001f);
        ValueAnimator second = ReflectionHelpers.getField(layer, "transition");
        second.setCurrentPlayTime(180);
        float search = ReflectionHelpers.getField(layer, "searchAlpha");
        float tikTok = ReflectionHelpers.getField(layer, "tikTokAlpha");
        layer.select(EdifySectionAtmosphere.NORMAL);
        assertEquals(search, (float) ReflectionHelpers.getField(layer, "searchAlpha"), .001f);
        assertEquals(tikTok, (float) ReflectionHelpers.getField(layer, "tikTokAlpha"), .001f);
        ((ValueAnimator) ReflectionHelpers.getField(layer, "transition")).end();
        assertEquals(0, (float) ReflectionHelpers.getField(layer, "searchAlpha"), 0);
        assertEquals(0, (float) ReflectionHelpers.getField(layer, "tikTokAlpha"), 0);
        assertNull(ReflectionHelpers.getField(layer, "search"));
        layer.close();
    }

    @Test public void dustStopsOnDestinationChangePauseHideAndDetach() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        EdifySectionAtmosphere layer = new EdifySectionAtmosphere(activity);
        root.addView(layer);
        Object attach = ReflectionHelpers.getField(layer, "mAttachInfo");
        ReflectionHelpers.setField(attach, "mWindowVisibility", View.VISIBLE);
        layer.setResumed(true);
        layer.select(EdifySectionAtmosphere.SEARCH);
        assertTrue(ReflectionHelpers.getField(layer, "scheduled"));
        layer.select(EdifySectionAtmosphere.TIKTOK);
        assertFalse(ReflectionHelpers.getField(layer, "scheduled"));
        layer.select(EdifySectionAtmosphere.SEARCH);
        layer.setResumed(false);
        assertFalse(ReflectionHelpers.getField(layer, "scheduled"));
        layer.setResumed(true);
        layer.setVisibility(View.INVISIBLE);
        assertFalse(ReflectionHelpers.getField(layer, "scheduled"));
        layer.setVisibility(View.VISIBLE);
        assertTrue(ReflectionHelpers.getField(layer, "scheduled"));
        root.removeView(layer);
        assertFalse(ReflectionHelpers.getField(layer, "scheduled"));
    }
}
