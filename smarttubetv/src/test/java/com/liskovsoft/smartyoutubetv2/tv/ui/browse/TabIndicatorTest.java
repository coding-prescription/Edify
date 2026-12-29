package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.Activity;
import android.app.Application;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokDestination;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27, application = Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class TabIndicatorTest {
    @Test public void foregroundDrawerUsesHeldSearchTabAndDoesNotFinishPlayback() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        EdifyForegroundHeader header = new EdifyForegroundHeader(activity, new Button(activity));
        activity.setContentView(header);
        EdifyHorizontalNavigation navigation = ReflectionHelpers.getField(header, "navigation");
        View tab = navigation.buttonFor(EdifyHorizontalNavigation.SEARCH);
        assertTrue(tab.performLongClick());
        android.app.Dialog drawer = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertNotNull(drawer);
        assertTrue(drawer.isShowing());
        assertFalse(activity.isFinishing());
        drawer.dismiss();
        assertFalse(activity.isFinishing());
    }

    @Test public void overshootsOnceAndPreservesMomentumOnReversal() {
        TabIndicator.Spring x = new TabIndicator.Spring();
        x.target = 100;
        x.advance(.157);
        assertEquals(104.32, x.value, .1);
        x.advance(.153);
        assertEquals(100, x.value, .4);
        x.snap(0);
        x.target = 100;
        x.advance(.060);
        float velocity = x.velocity, previous = x.value;
        x.target = -100;
        assertEquals(velocity, x.velocity, 0);
        x.advance(.001);
        assertTrue(x.value > previous);
        x.advance(.30);
        assertEquals(-100, x.value, 1);
    }

    @Test public void neutralBaseAndTravelingTintDoNotResizeOrMoveTabs() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TikTokDestination.replacePlaylists(activity, true);
        View strip = activity.getLayoutInflater().inflate(R.layout.edify_horizontal_navigation, null);
        int[] held = {Integer.MIN_VALUE};
        EdifyHorizontalNavigation navigation = new EdifyHorizontalNavigation(activity.getLayoutInflater(), strip,
                new EdifyHorizontalNavigation.Actions() {
                    @Override public void onNavigationTabFocused(int id) {}
                    @Override public void activateNavigation(int id) {}
                    @Override public void focusHeaderEdge(boolean right) {}
                    @Override public void focusAboveTabs() {}
                    @Override public void enterActiveNavigation() {}
                    @Override public boolean openHorizontalTabMenu(int id) { held[0] = id; return true; }
                });
        LinearLayout tabs = strip.findViewById(R.id.edify_navigation_tabs);
        Button home = (Button) navigation.buttonFor(MediaGroup.TYPE_HOME);
        Button tik = (Button) navigation.buttonFor(MediaGroup.TYPE_USER_PLAYLISTS);
        activity.setContentView(strip);
        assertTrue(tik.performLongClick());
        assertEquals(MediaGroup.TYPE_USER_PLAYLISTS, held[0]);
        strip.measure(View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(90, View.MeasureSpec.EXACTLY));
        strip.layout(0, 0, 1800, 90);
        home.setFocusableInTouchMode(true);
        tik.setFocusableInTouchMode(true);
        assertTrue(home.requestFocus());
        TabIndicator indicator = ReflectionHelpers.getField(navigation, "indicator");
        indicator.doFrame(1000000000L);
        indicator.doFrame(1400000000L);
        TabIndicator.Spring left = ReflectionHelpers.getField(indicator, "left");
        TabIndicator.Spring color = ReflectionHelpers.getField(indicator, "color");
        TabIndicator.Spring width = ReflectionHelpers.getField(indicator, "width");
        assertEquals(home.getLeft(), left.value, 0);
        int original = tik.getWidth(), origin = tik.getLeft();
        assertTrue(tik.requestFocus());
        indicator.doFrame(1500000000L);
        indicator.doFrame(1540000000L);
        assertTrue(color.value > 0 && color.value < 1);
        assertTrue(left.value > home.getLeft() && left.value < origin);
        float mid = left.value, velocity = left.velocity;
        assertTrue(home.requestFocus());
        assertEquals(mid, left.value, 0);
        assertEquals(velocity, left.velocity, 0);
        indicator.doFrame(1900000000L);
        assertEquals(0, color.value, 0);
        assertTrue(tik.requestFocus());
        indicator.doFrame(2000000000L);
        indicator.doFrame(2400000000L);
        assertEquals(1, color.value, 0);
        assertEquals(original, width.value, 0);
        assertEquals(origin, left.value, 0);
        assertEquals(home.getPaddingStart(), tik.getPaddingStart());
        assertEquals(home.getPaddingTop(), tik.getPaddingTop());
        assertEquals(home.getTextSize(), tik.getTextSize(), 0);
        assertEquals(home.getHeight(), tik.getHeight());
        assertEquals(((ColorDrawable) home.getBackground().getCurrent()).getColor(),
                ((ColorDrawable) tik.getBackground().getCurrent()).getColor());
        home.setSelected(true);
        tik.setSelected(true);
        assertEquals(((GradientDrawable) home.getBackground().getCurrent()).getColor().getDefaultColor(),
                ((GradientDrawable) tik.getBackground().getCurrent()).getColor().getDefaultColor());
        assertEquals(original, tik.getWidth());
        assertEquals(origin, tik.getLeft());
        assertTrue(home.requestFocus());
        activity.setContentView(new View(activity));
        assertFalse(tabs.isAttachedToWindow());
        assertFalse((boolean) ReflectionHelpers.getField(indicator, "scheduled"));
    }
}
