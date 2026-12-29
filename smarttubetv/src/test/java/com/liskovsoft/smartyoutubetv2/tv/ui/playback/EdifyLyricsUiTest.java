package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.util.ReflectionHelpers;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27, application = Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class EdifyLyricsUiTest {
    private final Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
    private final LinearLayout root = new LinearLayout(activity);

    private void layout() {
        root.setOrientation(LinearLayout.VERTICAL);
        if (root.getParent() == null) activity.setContentView(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(520, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 760, 520);
    }

    private TextView button() {
        TextView view = new TextView(activity);
        view.setFocusableInTouchMode(true);
        root.addView(view, -1, 42);
        return view;
    }

    @Test public void glassPreservesColorAndRelativeOpacityAndIconsStayBesideLabels() {
        assertEquals(0x28455470, EdifyVinylPlayer.lighterGlass(0x89455470));
        assertEquals(0x0fe2ebff, EdifyVinylPlayer.lighterGlass(0x32e2ebff));
        assertEquals(0x0eedf3fc, EdifyVinylPlayer.lighterGlass(0x30edf3fc));
        TextView pill = new EdifyVinylPlayer.CenteredAction(activity);
        pill.setGravity(android.view.Gravity.CENTER);
        pill.setCompoundDrawablePadding(7);
        root.addView(pill, -1, 50);
        for (int label : new int[]{R.string.edify_background_on, R.string.edify_background_off,
                R.string.edify_show_lyrics, R.string.edify_hide_lyrics}) {
            boolean background = label == R.string.edify_background_on || label == R.string.edify_background_off;
            pill.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    background ? R.drawable.edify_vinyl_pulse : R.drawable.edify_vinyl_lyrics, 0, 0, 0);
            pill.setText(label);
            layout();
            android.graphics.drawable.Drawable icon = pill.getCompoundDrawablesRelative()[0];
            assertTrue(icon.getBounds().left > 0);
            assertEquals(760, pill.getWidth());
            assertEquals(icon.getIntrinsicWidth(), icon.getBounds().width());
        }
    }

    @Test public void panelReservesButtonAndReversesWithoutLosingFocus() {
        root.setLayoutParams(new FrameLayout.LayoutParams(-1, -2));
        root.addView(new View(activity), -1, 36);
        View upcoming = new View(activity);
        root.addView(upcoming, -1, 60);
        FrameLayout details = new FrameLayout(activity);
        root.addView(details, -1, -2);
        View about = new View(activity);
        about.setMinimumHeight(80);
        details.addView(about, -1, 80);
        LyricsView lyrics = new LyricsView(activity);
        details.addView(lyrics, -1, -1);
        lyrics.setVisibility(View.GONE);
        LinearLayout row = new LinearLayout(activity);
        root.addView(row, -1, 42);
        TextView action = button();
        layout();
        action.requestFocus();
        LyricsTransition transition = new LyricsTransition(root, details, about, lyrics, upcoming, row);
        ActivationHalo.start(action);
        Map<View, ActivationHalo> running = ReflectionHelpers.getStaticField(ActivationHalo.class, "running");
        ActivationHalo halo = running.get(action);
        transition.change(true, 520, true, null);
        ValueAnimator opening = ReflectionHelpers.getField(transition, "animator");
        assertEquals(330, opening.getDuration());
        opening.setCurrentPlayTime(165);
        layout();
        int middle = details.getHeight();
        assertTrue(middle > 80 && middle < 442);
        assertTrue(lyrics.getAlpha() > 0 && lyrics.getAlpha() < 1);
        assertAttached(halo, action);
        transition.change(false, 520, true, null);
        layout();
        assertEquals(middle, details.getHeight());
        transition.finish();
        layout();
        assertAttached(halo, action);
        assertEquals(View.GONE, lyrics.getVisibility());
        View outgoing = new View(activity);
        details.addView(outgoing, -1, -1);
        transition.change(true, 520, true, outgoing);
        assertEquals(0, about.getAlpha(), 0);
        transition.finish();
        assertEquals(View.GONE, outgoing.getVisibility());
        layout();
        assertTrue(action.hasFocus());
        assertEquals(1, lyrics.getAlpha(), 0);
        assertEquals(Math.round(12 * root.getResources().getDisplayMetrics().density), details.getTop() - 36);
        assertEquals(details.getBottom(), action.getTop());
        assertEquals(520, action.getBottom());
        assertFalse(lyrics.isFocusable());
        assertFalse(lyrics.canScrollVertically(1));
        assertFalse(lyrics.canScrollVertically(-1));
        for (int code : new int[]{19, 20, 23, KeyEvent.KEYCODE_BACK})
            assertFalse(lyrics.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code)));
        assertEquals(View.VISIBLE, lyrics.getVisibility());
        transition.change(false, 520, true, null);
        transition.finish();
        layout();
        assertEquals(80, details.getHeight());
        assertTrue(action.hasFocus());
        root.removeView(action);
    }

    private void assertAttached(ActivationHalo halo, View action) {
        halo.onPreDraw();
        int[] location = new int[2], origin = new int[2];
        action.getLocationInWindow(location);
        action.getRootView().getLocationInWindow(origin);
        assertEquals(location[0] - origin[0] + action.getWidth() / 2f, halo.getX() + halo.getWidth() / 2f, 1);
        assertEquals(location[1] - origin[1] + action.getHeight() / 2f, halo.getY() + halo.getHeight() / 2f, 1);
    }

    @Test public void visibleMenuPreservesMotionButBackgroundDoesNot() {
        assertTrue(EdifyVinylRotation.visible(true, false, true, true));
        assertTrue(EdifyVinylRotation.visible(false, true, true, true));
        assertFalse(EdifyVinylRotation.visible(false, false, true, true));
        assertFalse(EdifyVinylRotation.visible(false, true, false, true));
        assertFalse(EdifyVinylRotation.visible(false, true, true, false));
    }

    @Test public void heldCommentsStayInsideAndBackReturnsToSave() {
        TextView save = button();
        TextView right = button();
        EdifyVinylComments panel = new EdifyVinylComments(activity, right, save);
        root.addView(panel, -1, 300);
        List<CommentItem> items = ReflectionHelpers.getField(panel, "items");
        for (int i = 0; i < 10; i++) {
            items.add((CommentItem) Proxy.newProxyInstance(CommentItem.class.getClassLoader(),
                    new Class[]{CommentItem.class}, (p, m, a) -> "getMessage".equals(m.getName()) ? "Synthetic" : null));
        }
        panel.show(true);
        panel.setReadingReady(true);
        layout();
        panel.enterManual();
        assertTrue(panel.hasFocus());
        RecyclerView list = ReflectionHelpers.getField(panel, "list");
        for (int code : new int[]{19, 20, 19}) {
            for (int i = 0; i < 150; i++) {
                assertTrue(root.dispatchKeyEvent(new KeyEvent(0, i, KeyEvent.ACTION_DOWN, code, i)));
                assertSame(panel, root.findFocus());
                if (code == 20 && i == 40) {
                    assertEquals(9, (int) ReflectionHelpers.getField(panel, "cursor"));
                    ReflectionHelpers.setField(panel, "loading", true);
                }
                if (code == 20 && i == 60) {
                    CommentGroup page = new CommentGroup() {
                        @Override public List<CommentItem> getComments() {
                            return java.util.Collections.nCopies(15, items.get(0));
                        }
                        @Override public String getNextCommentsKey() { return null; }
                    };
                    ReflectionHelpers.callInstanceMethod(panel, "append",
                            ReflectionHelpers.ClassParameter.from(long.class, 0L),
                            ReflectionHelpers.ClassParameter.from(CommentGroup.class, page));
                    assertFalse((boolean) ReflectionHelpers.getField(panel, "loading"));
                    assertEquals(25, items.size());
                }
                if (i == 100) {
                    list.getLayoutManager().removeAllViews();
                    list.getAdapter().notifyDataSetChanged();
                    assertSame(panel, root.findFocus());
                }
                layout();
            }
            assertEquals(code == 20 ? 24 : 0, (int) ReflectionHelpers.getField(panel, "cursor"));
            assertTrue(list.findViewHolderForAdapterPosition(code == 20 ? 24 : 0).itemView.isActivated());
            assertTrue(root.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code)));
        }
        for (int i = 0; i < 100; i++) {
            assertTrue(root.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)));
            assertTrue(root.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_DOWN)));
            layout();
            assertSame(panel, root.findFocus());
        }
        assertEquals(24, (int) ReflectionHelpers.getField(panel, "cursor"));
        assertTrue(panel.exitManual());
        assertTrue(save.hasFocus());
        panel.enterManual();
        assertTrue(panel.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)));
        assertTrue(right.hasFocus());
        panel.enterManual();
        assertTrue(panel.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT)));
        assertTrue(save.hasFocus());
    }

    @Test public void positionIsAuthoritativeAcrossStallsSeeksSpeedAndRepeat() {
        LyricsView view = new LyricsView(activity);
        root.addView(view, -1, 400);
        layout();
        Lyrics song = Lyrics.parse("[00:00]One\n[00:01]Two\n[00:02]Three");
        view.display(song, 1000, false);
        ValueAnimator motion = ReflectionHelpers.getField(view, "motion");
        for (int i = 0; i < 4; i++) view.display(song, 1000, false);
        assertFalse(motion.isRunning());
        assertEquals(1, (int) ReflectionHelpers.getField(view, "active"));
        view.sample(1999);
        assertEquals(1, (int) ReflectionHelpers.getField(view, "active"));
        view.sample(2000);
        assertEquals(2, (int) ReflectionHelpers.getField(view, "active"));
        view.display(song, 0, true);
        assertFalse(motion.isRunning());
        assertEquals(0, (int) ReflectionHelpers.getField(view, "active"));
        view.display(song, 2900, true);
        assertEquals(2, (int) ReflectionHelpers.getField(view, "active"));
        view.display(Lyrics.MISSING, 0, true);
        assertEquals(-1, (int) ReflectionHelpers.getField(view, "active"));
    }

    @Test public void burstIsBoundedAndRemovedOnDetach() {
        TextView control = button();
        layout();
        Map<View, ActivationHalo> running = ReflectionHelpers.getStaticField(ActivationHalo.class, "running");
        control.setEnabled(false);
        ActivationHalo.start(control);
        assertFalse(running.containsKey(control));
        control.setEnabled(true);
        for (int i = 0; i < 12; i++) ActivationHalo.start(control);
        assertEquals(1, running.size());
        ActivationHalo halo = running.get(control);
        assertEquals(200, halo.animate().getDuration());
        control.setTranslationX(16);
        root.setTranslationY(31);
        control.layout(22, 32, 260, 96);
        assertAttached(halo, control);
        root.removeView(control);
        assertTrue(running.isEmpty());
        assertNull(halo.getParent());
    }
}
