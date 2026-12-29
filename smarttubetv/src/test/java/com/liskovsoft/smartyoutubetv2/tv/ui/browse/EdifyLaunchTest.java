package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import org.junit.Before;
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
public class EdifyLaunchTest {
    private FrameLayout root;
    private Button tab;

    @Before public void window() {
        Activity host = Robolectric.buildActivity(Activity.class).setup().get();
        root = new FrameLayout(host) {
            @Override public boolean hasWindowFocus() { return focused; }
        };
        tab = new Button(host);
        tab.setFocusableInTouchMode(true);
        root.addView(tab);
        host.setContentView(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 960, 540);
    }

    @Test public void onlyNewRootWithoutPlaybackGetsLogo() {
        assertTrue(EdifyLaunch.showLogo(true, false, false));
        assertFalse(EdifyLaunch.showLogo(false, false, false));
        assertFalse(EdifyLaunch.showLogo(true, true, false));
        assertFalse(EdifyLaunch.showLogo(true, false, true));
    }

    @Test public void firstDrawDoesNotNeedNetworkAndLogoNeverConsumesInput() {
        EdifyLaunch launch = new EdifyLaunch(root, () -> tab, true);
        ImageView logo = ReflectionHelpers.getField(launch, "logo");
        assertFalse(logo.isFocusable());
        assertFalse(logo.isClickable());
        assertTrue(launch.onPreDraw());
        assertEquals(270, logo.animate().getDuration());
        assertEquals(0, logo.animate().getStartDelay());
        assertTrue(tab.hasFocus());
        launch.close();
        assertNull(ReflectionHelpers.getField(launch, "logo"));
    }

    @Test public void existingLocalSelectionIsPreserved() {
        Button local = new Button(root.getContext());
        local.setFocusableInTouchMode(true);
        root.addView(local);
        assertTrue(local.requestFocus());
        EdifyLaunch launch = new EdifyLaunch(root, () -> tab, false);
        assertTrue(launch.onPreDraw());
        assertTrue(local.hasFocus());
        assertNull(ReflectionHelpers.getField(launch, "logo"));
        launch.close();
    }

    @Test public void exitBeforeLayoutCancelsCallbacksAndDoesNotRecreateLogo() {
        EdifyLaunch launch = new EdifyLaunch(root, () -> { throw new AssertionError(); }, true);
        launch.close();
        launch.close();
        assertTrue(launch.onPreDraw());
        assertNull(ReflectionHelpers.getField(launch, "logo"));
    }

    @Test public void unavailableTabDoesNotBlockDrawingOrDismissal() {
        EdifyLaunch launch = new EdifyLaunch(root, () -> null, true);
        assertTrue(launch.onPreDraw());
        ImageView logo = ReflectionHelpers.getField(launch, "logo");
        assertEquals(0, logo.animate().getStartDelay());
        launch.close();
    }

    private boolean focused = true;

    @Test public void focusBeforeCommitCannotStartExit() {
        EdifyLaunch launch = new EdifyLaunch(root, () -> tab, true);
        launch.onPreDraw();
        launch.checkReady();
        assertTrue(ReflectionHelpers.getField(launch, "ready"));
        assertFalse(ReflectionHelpers.getField(launch, "exiting"));
        ReflectionHelpers.callInstanceMethod(launch, "committed");
        assertTrue(ReflectionHelpers.getField(launch, "exiting"));
        launch.close();
    }

    @Test public void commitBeforeFocusWaitsForWindow() {
        focused = false;
        EdifyLaunch launch = new EdifyLaunch(root, () -> tab, true);
        launch.onPreDraw();
        ReflectionHelpers.callInstanceMethod(launch, "committed");
        assertFalse(ReflectionHelpers.getField(launch, "exiting"));
        focused = true;
        launch.checkReady();
        assertTrue(ReflectionHelpers.getField(launch, "exiting"));
        launch.close();
    }

    @Test public void pauseBeforeCommitNeverReshowsLogo() {
        EdifyLaunch launch = new EdifyLaunch(root, () -> tab, true);
        launch.onPreDraw();
        launch.cancelLogo();
        ReflectionHelpers.callInstanceMethod(launch, "committed");
        launch.checkReady();
        assertNull(ReflectionHelpers.getField(launch, "logo"));
        launch.close();
    }

    @Test public void noTabFailsOpenAfterCommit() {
        EdifyLaunch launch = new EdifyLaunch(root, () -> null, true);
        launch.onPreDraw();
        ReflectionHelpers.callInstanceMethod(launch, "committed");
        assertTrue(ReflectionHelpers.getField(launch, "exiting"));
        assertFalse(ReflectionHelpers.getField(launch, "ready"));
        launch.close();
    }
}
