package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.ListView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.text.DateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, application = Application.class)
public class TikTokInboxPanelTest {
    @Test
    public void emptyCountNavigationAndLiveUpdatesUseSavedPostIdentity() {
        List<TikTokInbox.Entry> posts = new ArrayList<>();
        int[] tab = {0};
        int[] setupClicks = {0};
        TikTokInboxPanel panel = new TikTokInboxPanel(context(), posts, () -> setupClicks[0]++,
                () -> tab[0]++, entry -> fail("Focus must not open a post"), entry -> {});
        ReflectionHelpers.setField(panel, "mParent", ReflectionHelpers.createNullProxy(ViewParent.class));
        ListView list = ReflectionHelpers.getField(panel, "list");
        Button setup = ReflectionHelpers.getField(panel, "setup");
        TextView count = ReflectionHelpers.getField(panel, "count");
        TextView empty = ReflectionHelpers.getField(panel, "empty");
        assertEquals("0 videos received", count.getText());
        assertEquals(View.VISIBLE, empty.getVisibility());
        assertEquals(View.GONE, list.getVisibility());
        panel.focusInbox();
        assertTrue(setup.hasFocus());
        assertTrue(setup.performClick());
        assertEquals(1, setupClicks[0]);

        posts.add(post("101"));
        panel.dataChanged(false);
        assertEquals("1 video received", count.getText());
        assertEquals(View.GONE, empty.getVisibility());
        key(setup, KeyEvent.KEYCODE_DPAD_RIGHT);
        assertTrue(list.hasFocus());
        assertEquals(0, list.getSelectedItemPosition());
        key(list, KeyEvent.KEYCODE_DPAD_UP);
        assertEquals(1, tab[0]);

        key(list, KeyEvent.KEYCODE_DPAD_LEFT);
        assertTrue(setup.hasFocus());
        posts.add(0, post("102"));
        panel.dataChanged(false);
        key(setup, KeyEvent.KEYCODE_DPAD_RIGHT);
        assertTrue(list.hasFocus());
        assertEquals(1, list.getSelectedItemPosition());
        assertEquals("101", ((TikTokInbox.Entry) list.getSelectedItem()).id);
        assertEquals("2 videos received", count.getText());

        panel.rememberFocusedRow();
        posts.add(0, post("103"));
        panel.dataChanged(false);
        assertTrue(list.hasFocus());
        assertEquals("101", ((TikTokInbox.Entry) list.getSelectedItem()).id);
        posts.remove(2);
        panel.dataChanged(false);
        assertEquals("102", ((TikTokInbox.Entry) list.getSelectedItem()).id);
    }

    @Test
    public void removedPlaybackPostRestoresNearestRowAndListeningAloneLooksReady() {
        TikTokInboxFocus focus = new TikTokInboxFocus();
        List<TikTokInbox.Entry> posts = Arrays.asList(post("300"), post("200"), post("100"));
        focus.remember("200", 1);
        assertEquals(2, focus.restore(Arrays.asList(post("400"), post("300"), post("200"), post("100"))));
        assertEquals(1, focus.restore(Arrays.asList(posts.get(0), posts.get(2))));
        assertEquals("Ready to Receive", TikTokInboxPanel.receiverLabel("Listening"));
        assertEquals("Receiver unavailable on this port",
                TikTokInboxPanel.receiverLabel("Receiver unavailable on this port"));
        assertEquals("Looking for a local network", TikTokInboxPanel.receiverLabel("Looking for a local network"));
    }

    @Test
    public void bindingAndRecyclingKeepSavedMetadataAndActions() {
        List<TikTokInbox.Entry> entries = new ArrayList<>();
        long received = 1785840000000L;
        TikTokInbox.Entry saved = new TikTokInbox.Entry("9999", "handle", received,
                "Saved caption", "Creator name", "https://example.test/unused.jpg");
        entries.add(saved);
        List<TikTokInbox.Entry> opened = new ArrayList<>();
        List<TikTokInbox.Entry> removed = new ArrayList<>();
        TikTokInboxPanel panel = new TikTokInboxPanel(context(), entries, () -> {}, () -> {},
                opened::add, removed::add);
        ListView list = ReflectionHelpers.getField(panel, "list");
        ListAdapter adapter = list.getAdapter();
        View row = adapter.getView(0, null, list);
        long savedId = adapter.getItemId(0);
        assertTrue(adapter.hasStableIds());
        assertEquals("Saved caption", label(row, "title").getText());
        assertEquals("Creator name · @handle", label(row, "creator").getText());
        assertEquals(DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(received)),
                label(row, "date").getText());
        assertFalse(label(row, "play").isFocusable());
        assertEquals(4, ((LinearLayout) row).getChildCount());
        assertTrue(list.performItemClick(row, 0, savedId));
        assertTrue(list.getOnItemLongClickListener().onItemLongClick(list, row, 0, savedId));
        assertEquals(Arrays.asList(saved), opened);
        assertEquals(Arrays.asList(saved), removed);

        entries.add(0, post("101"));
        panel.dataChanged(false);
        assertEquals(savedId, adapter.getItemId(1));
        row.setActivated(true);
        label(row, "play").setVisibility(View.VISIBLE);
        assertSame(row, adapter.getView(0, row, list));
        assertEquals("TikTok by @creator", label(row, "title").getText());
        assertEquals("@creator", label(row, "creator").getText());
        assertFalse(row.isActivated());
        assertEquals(View.INVISIBLE, label(row, "play").getVisibility());
    }

    @Test
    public void statusPillTracksReadyStoppedAndFailedReceiver() {
        TikTokInboxPanel panel = new TikTokInboxPanel(context(), new ArrayList<>(),
                () -> {}, () -> {}, entry -> {}, entry -> {});
        TextView status = ReflectionHelpers.getField(panel, "status");
        assertEquals("Receiver stopped", status.getText());
        panel.showReceiverStatus("Listening");
        assertEquals("Ready to Receive", status.getText());
        int green = status.getCurrentTextColor();
        panel.showReceiverStatus("Receiver unavailable on this port");
        assertEquals("Receiver unavailable on this port", status.getText());
        assertNotEquals(green, status.getCurrentTextColor());
    }

    @Test public void returningFromPlaybackSelectsFirstAvailableRowOnlyWhenReady() {
        List<TikTokInbox.Entry> entries = new ArrayList<>();
        TikTokInboxPanel panel = new TikTokInboxPanel(context(), entries, () -> {}, () -> {},
                entry -> fail("Focus must not start playback"), entry -> {});
        android.app.Activity activity = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup().get();
        activity.setContentView(panel);
        assertFalse(panel.focusFirstItem());
        entries.add(post("101"));
        entries.add(post("102"));
        panel.dataChanged(false);
        panel.measure(View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY));
        panel.layout(0, 0, 960, 540);
        ListView list = ReflectionHelpers.getField(panel, "list");
        assertTrue(panel.focusFirstItem());
        assertTrue(list.hasFocus());
        assertEquals(0, list.getSelectedItemPosition());
    }

    private static TextView label(View row, String field) {
        return ReflectionHelpers.getField(row, field);
    }

    private static void key(View view, int code) {
        assertTrue(view.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code)));
    }

    private static TikTokInbox.Entry post(String id) {
        return new TikTokInbox.Entry(id, "creator", 0, null, null, null);
    }

    private static Context context() {
        Context base = RuntimeEnvironment.getApplication();
        Resources real = base.getResources();
        Resources test = new Resources(real.getAssets(), real.getDisplayMetrics(), real.getConfiguration()) {
            @Override public Drawable getDrawable(int id, Theme theme) {
                return (id >>> 24) == 0x7f ? new ColorDrawable(Color.TRANSPARENT) : super.getDrawable(id, theme);
            }

            @Override public String getQuantityString(int id, int quantity, Object... args) {
                return quantity + (quantity == 1 ? " video received" : " videos received");
            }
        };
        return new ContextWrapper(base) {
            @Override public Resources getResources() { return test; }
        };
    }
}
