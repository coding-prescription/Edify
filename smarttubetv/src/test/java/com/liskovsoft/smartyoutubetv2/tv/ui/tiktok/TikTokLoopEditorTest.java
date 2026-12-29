package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Color;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.WebView;
import android.widget.TextView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.FrameLayout;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.RealObject;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowWebView;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import com.liskovsoft.smartyoutubetv2.tv.ui.playback.EdifySpeedGesture;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, application = Application.class, shadows = TikTokLoopEditorTest.LocalEmbed.class)
public class TikTokLoopEditorTest {
    @After
    public void releaseLocalPlayback() {
        TikTokDestination playing = ReflectionHelpers.getStaticField(TikTokDestination.class, "audible");
        if (playing != null) playing.hide();
    }

    @Test
    public void endpointsDefaultForExistingPostsPersistByCanonicalIdAndResetIndependently() {
        Context context = RuntimeEnvironment.getApplication();
        TikTokInbox.Entry existing = new TikTokInbox.Entry("123", "creator", 10, "caption", null, null);
        TikTokLoopPreferences preferences = new TikTokLoopPreferences(context);
        assertEquals(0, preferences.get(existing.id), 0);
        preferences.set(existing.id, 8.7);
        preferences.set("124", 4.1);
        preferences = new TikTokLoopPreferences(context);
        assertEquals(8.7, preferences.get(existing.id), 0);
        preferences.set(existing.id, 0);
        assertEquals(0, preferences.get(existing.id), 0);
        assertEquals(4.1, preferences.get("124"), 0);
        preferences.set("124", Double.POSITIVE_INFINITY);
        assertEquals(0, preferences.get("124"), 0);
        assertEquals("caption", existing.title());
    }

    @Test
    public void clampsAnEndpointToTheActualDurationAndMinimum() {
        assertEquals(1, TikTokLoopClock.clampEndpoint(.1, 8.3), 0);
        assertEquals(8.3, TikTokLoopClock.clampEndpoint(12, 8.3), 0);
        assertEquals(8.3, TikTokLoopClock.clampEndpoint(Double.NaN, 8.3), 0);
        assertEquals(.5, TikTokLoopClock.clampEndpoint(3, .5), 0);
    }

    @Test
    public void tiktokContextOffersTheLoopEditorWithoutUnusedActions() {
        Context context = withTestDrawables(RuntimeEnvironment.getApplication());
        TikTokDestination destination = new TikTokDestination(context, () -> {}, () -> {});
        ReflectionHelpers.setField(destination, "current",
                new TikTokInbox.Entry("123", "creator", 10, "caption", null, null));
        ReflectionHelpers.callInstanceMethod(destination, "buildPlayer");
        List<String> labels = new ArrayList<>();
        collectLabels(destination, labels);
        assertTrue(labels.contains("Loop Editor"));
        assertTrue(labels.contains("Use embedded controls"));
        assertFalse(labels.contains("Comments"));
        assertFalse(labels.contains("Sound Settings"));
        assertFalse(labels.contains("Speed"));
    }

    @Test
    public void contextActionsHaveIdenticalHeightAndOnlyTheRequestedIcons() {
        Context context = withTestDrawables(RuntimeEnvironment.getApplication());
        TikTokDestination destination = new TikTokDestination(context, () -> {}, () -> {});
        ReflectionHelpers.setField(destination, "current",
                new TikTokInbox.Entry("123", "creator", 10, "caption", null, null));
        ReflectionHelpers.callInstanceMethod(destination, "buildPlayer");
        Button loop = ReflectionHelpers.getField(destination, "loopEditorButton");
        LinearLayout actions = (LinearLayout) loop.getParent();
        actions.measure(View.MeasureSpec.makeMeasureSpec(440, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST));
        Button inbox = (Button) actions.getChildAt(0);
        assertSame(loop, actions.getChildAt(1));
        Button remove = (Button) actions.getChildAt(2);
        assertEquals("Inbox", inbox.getText().toString());
        assertEquals("Remove", remove.getText().toString());
        assertEquals("Loop Editor", loop.getText().toString());
        assertNotNull(inbox.getCompoundDrawablesRelative()[0]);
        assertNotNull(remove.getCompoundDrawablesRelative()[0]);
        for (Drawable icon : loop.getCompoundDrawablesRelative()) assertNull(icon);
        for (Button action : new Button[] {inbox, remove, loop}) {
            assertEquals(loop.getMeasuredHeight(), action.getMeasuredHeight());
            assertEquals(1, action.getMaxLines());
            assertEquals(loop.getPaddingTop(), action.getPaddingTop());
            assertEquals(loop.getPaddingBottom(), action.getPaddingBottom());
            assertEquals(loop.getTextSize(), action.getTextSize(), 0);
        }
    }

    @Test
    public void embeddedEntryBackAndPlaybackUseTheSameWebViewAndRestoreNativePlay() {
        TikTokDestination destination = openLocalPlayer();
        Button provider = ReflectionHelpers.getField(destination, "provider");
        FrameLayout video = ReflectionHelpers.getField(destination, "video");
        LocalWebView web = (LocalWebView) video.getChildAt(0);
        assertFalse(web.isFocusable());
        assertTrue(provider.performClick());
        assertTrue(web.isFocusable());
        assertEquals(1, web.focusRequests);
        assertEquals(1, video.getChildCount());
        ShadowWebView shadow = Shadow.extract(web);
        assertNull(shadow.getLastEvaluatedJavascript());

        assertTrue(destination.onBack());
        Button nativePlay = ReflectionHelpers.getField(destination, "play");
        assertTrue(nativePlay.hasFocus());
        assertFalse(web.isFocusable());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, web.getImportantForAccessibility());
        assertSame(web, video.getChildAt(0));

        assertTrue(nativePlay.performClick());
        assertTrue(web.isFocusable());
        assertEquals(2, web.focusRequests);
        TikTokEmbed embed = ReflectionHelpers.getField(destination, "embed");
        LocalEmbed local = Shadow.extract(embed);
        local.events.state(1);
        assertTrue(nativePlay.hasFocus());
        assertEquals("Pause", nativePlay.getContentDescription());
        assertFalse(web.isFocusable());
        assertSame(web, video.getChildAt(0));

        TikTokOverlayController chrome = ReflectionHelpers.getField(destination, "overlays");
        chrome.windowFocused(true);
        local.events.time(2, 12);
        ReflectionHelpers.callInstanceMethod(destination, "seekKey",
                ReflectionHelpers.ClassParameter.from(int.class, KeyEvent.KEYCODE_DPAD_LEFT),
                ReflectionHelpers.ClassParameter.from(KeyEvent.class,
                        new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT)));
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(6000, java.util.concurrent.TimeUnit.MILLISECONDS);
        assertTrue(chrome.isVisible());
        ReflectionHelpers.callInstanceMethod(destination, "seekKey",
                ReflectionHelpers.ClassParameter.from(int.class, KeyEvent.KEYCODE_DPAD_UP),
                ReflectionHelpers.ClassParameter.from(KeyEvent.class,
                        new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)));
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(4000, java.util.concurrent.TimeUnit.MILLISECONDS);
        assertFalse(chrome.isVisible());
        local.events.state(3);
        local.events.state(2);
        local.events.state(1);
        assertFalse(chrome.isVisible());
        long now = SystemClock.uptimeMillis();
        assertTrue(destination.handleImmersiveKey(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0)));
        assertTrue(destination.handleImmersiveKey(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0)));
        assertTrue(chrome.isVisible());
        assertSame(web, video.getChildAt(0));
    }

    @Test
    public void holdingLoopEditorTogglesOnlyThisPostAndPreservesTheSavedEndpoint() {
        Context context = RuntimeEnvironment.getApplication();
        TikTokLoopPreferences preferences = new TikTokLoopPreferences(context);
        preferences.set("123", 6.3);
        preferences.setEnabled("123", true);
        preferences.setEnabled("124", false);
        TikTokDestination destination = openLocalPlayer();
        Button button = ReflectionHelpers.getField(destination, "loopEditorButton");
        EdifySpeedGesture gesture = ReflectionHelpers.getField(destination, "loopGesture");
        TikTokEmbed embed = ReflectionHelpers.getField(destination, "embed");
        LocalEmbed local = Shadow.extract(embed);
        TikTokSequence<String> sequence = ReflectionHelpers.getField(destination, "sequence");
        sequence.cycleRepeat();
        sequence.cycleRepeat();
        ReflectionHelpers.callInstanceMethod(destination, "configureLoop");
        assertEquals(6.3, local.endpoint, 0);
        // The host fixture has no window. Give its root a parent so View.isShown()
        // matches the attached player while the shared remote gesture runs.
        ReflectionHelpers.setField(destination, "mParent", ReflectionHelpers.createNullProxy(ViewParent.class));
        assertTrue(button.requestFocus());
        assertTrue(button.isShown());
        ShadowToast.reset();

        remotePress(gesture, button, 1050);
        preferences = new TikTokLoopPreferences(context);
        assertFalse(preferences.isEnabled("123"));
        assertFalse(preferences.isEnabled("124"));
        assertEquals(6.3, preferences.get("123"), 0);
        assertTrue(button.hasFocus());
        assertTrue(button.isFocusable());
        assertTrue(button.getAlpha() < .6f);
        assertTrue(local.repeatOne);
        assertEquals(0, local.endpoint, 0);
        remotePress(gesture, button, 50);
        assertNull(ShadowToast.getTextOfLatestToast());

        remotePress(gesture, button, 1050);
        assertTrue(preferences.isEnabled("123"));
        assertFalse(preferences.isEnabled("124"));
        assertEquals(6.3, local.endpoint, 0);
        assertEquals(1, button.getAlpha(), 0);
        assertNull(ShadowToast.getTextOfLatestToast());
        remotePress(gesture, button, 50);
        assertTrue(ShadowToast.getTextOfLatestToast().contains("reliable playback clock"));
    }

    private static void remotePress(EdifySpeedGesture gesture, Button button, long duration) {
        long down = SystemClock.uptimeMillis();
        int center = KeyEvent.KEYCODE_DPAD_CENTER;
        assertTrue(gesture.onKey(button, center, new KeyEvent(down, down, KeyEvent.ACTION_DOWN, center, 0)));
        assertTrue(gesture.onKey(button, center, new KeyEvent(down, down + duration, KeyEvent.ACTION_UP, center, 0)));
    }

    @Test
    public void miniToggleKeepsTheProviderAttachedAndRestartsTheImmersiveTimer() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("edify_tiktok_presentation", Context.MODE_PRIVATE).edit().clear().commit();
        TikTokDestination destination = openLocalPlayer();
        Button toggle = ReflectionHelpers.getField(destination, "miniToggle");
        Button shuffle = ReflectionHelpers.getField(destination, "shuffle");
        assertSame(toggle, ((LinearLayout) shuffle.getParent()).getChildAt(0));
        FrameLayout video = ReflectionHelpers.getField(destination, "video");
        View stage = (View) video.getParent();
        View web = video.getChildAt(0);
        TikTokEmbed embed = ReflectionHelpers.getField(destination, "embed");
        LocalEmbed local = Shadow.extract(embed);
        TikTokSequence<String> sequence = ReflectionHelpers.getField(destination, "sequence");
        sequence.cycleRepeat();
        sequence.cycleRepeat();
        ReflectionHelpers.setField(destination, "loopEndpoint", 6.3);
        ReflectionHelpers.callInstanceMethod(destination, "configureLoop");
        local.events.state(1);
        local.events.time(2.1, 9);
        TikTokOverlayController chrome = ReflectionHelpers.getField(destination, "overlays");
        chrome.windowFocused(true);
        assertTrue(toggle.performClick());
        assertTrue(toggle.isSelected());
        assertTrue(toggle.hasFocus());
        assertFalse(destination.isImmersivePlayer());
        assertSame(stage, video.getParent());
        assertSame(web, video.getChildAt(0));
        assertSame(embed, ReflectionHelpers.getField(destination, "embed"));
        assertEquals(2.1, (double) ReflectionHelpers.getField(destination, "elapsed"), 0);
        assertTrue(local.repeatOne);
        assertEquals(6.3, local.endpoint, 0);
        TikTokDestination nextLaunch = new TikTokDestination(context, () -> {}, () -> {});
        assertTrue(ReflectionHelpers.<Boolean>getField(nextLaunch, "mini"));
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(8000, java.util.concurrent.TimeUnit.MILLISECONDS);
        assertTrue(chrome.isVisible());
        assertTrue(toggle.performClick());
        assertFalse(toggle.isSelected());
        assertTrue(toggle.hasFocus());
        assertTrue(destination.isImmersivePlayer());
        assertSame(web, video.getChildAt(0));
        assertSame(stage, video.getParent());
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(4000, java.util.concurrent.TimeUnit.MILLISECONDS);
        assertFalse(chrome.isVisible());
    }

    private static TikTokDestination openLocalPlayer() {
        Context context = withTestDrawables(RuntimeEnvironment.getApplication());
        TikTokDestination destination = new TikTokDestination(context, () -> {}, () -> {});
        destination.setVisibility(View.VISIBLE);
        ReflectionHelpers.setField(destination, "active", true);
        ReflectionHelpers.setField(destination, "inboxOpen", false);
        ReflectionHelpers.setField(destination, "current",
                new TikTokInbox.Entry("123", "creator", 10, "caption", null, null));
        ReflectionHelpers.callInstanceMethod(destination, "buildPlayer");
        ReflectionHelpers.callInstanceMethod(destination, "beginPlayback");
        return destination;
    }

    @Implements(value = TikTokEmbed.class, isInAndroidSdk = false)
    public static class LocalEmbed {
        @RealObject private TikTokEmbed embed;
        private TikTokPlaybackAttempt.Events events;
        private boolean repeatOne;
        private double endpoint;

        @Implementation
        protected void __constructor__(Context context, ViewGroup parent, String id, TikTokPlaybackAttempt.Events events) {
            this.events = events;
            ReflectionHelpers.setField(embed, "attempt", new TikTokPlaybackAttempt(
                    new Handler(Looper.getMainLooper()), id, events, message -> {}, false));
            WebView web = new LocalWebView(context);
            web.setFocusable(false);
            web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            ReflectionHelpers.setField(embed, "web", web);
            parent.addView(web);
        }

        @Implementation
        protected void configureLoop(boolean repeatOne, double endpoint) {
            this.repeatOne = repeatOne;
            this.endpoint = endpoint;
        }

        @Implementation
        protected boolean hasLoopClock() {
            return false;
        }
    }

    private static class LocalWebView extends WebView {
        private int focusRequests;

        LocalWebView(Context context) {
            super(context);
        }

        @Override
        public boolean requestFocus(int direction, Rect previous) {
            focusRequests++;
            return super.requestFocus(direction, previous);
        }
    }

    private static Context withTestDrawables(Context base) {
        Resources source = base.getResources();
        Resources resources = new Resources(source.getAssets(), source.getDisplayMetrics(), source.getConfiguration()) {
            @Override
            public Drawable getDrawable(int id, Theme theme) {
                if ((id >>> 24) == 0x7f) {
                    return new ColorDrawable(Color.TRANSPARENT);
                }
                return super.getDrawable(id, theme);
            }
        };
        return new ContextWrapper(base) {
            @Override
            public Resources getResources() {
                return resources;
            }
        };
    }

    private static void collectLabels(View view, List<String> labels) {
        if (view instanceof TextView) labels.add(((TextView) view).getText().toString());
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectLabels(group.getChildAt(i), labels);
        }
    }
}
