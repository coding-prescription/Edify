package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE)
public class TikTokResumeFocusTest {
    @Test
    public void restoresOnlyAfterWindowAndLayoutAreReadyAndDoesNotStealAgain() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        Button other = new Button(activity);
        Button tab = new Button(activity);
        other.setFocusableInTouchMode(true);
        tab.setFocusableInTouchMode(true);
        root.addView(other);
        root.addView(tab);
        activity.setContentView(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(120, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 500, 120);
        assertTrue(other.requestFocus());

        TikTokResumeFocus recovery = new TikTokResumeFocus();
        recovery.arm(true);
        recovery.restore(true, false, tab, null);
        recovery.restore(false, true, tab, null);
        recovery.restore(true, true, new Button(activity), null);
        assertTrue(other.hasFocus());
        assertFalse(tab.hasFocus());
        recovery.restore(true, true, tab, null);
        assertTrue(tab.hasFocus());
        assertTrue(other.requestFocus());
        recovery.restore(true, true, tab, null);
        assertTrue(other.hasFocus());
        recovery.arm(false);
        recovery.cancel();
        recovery.restore(true, true, tab, null);
        assertTrue(other.hasFocus());
    }
}
