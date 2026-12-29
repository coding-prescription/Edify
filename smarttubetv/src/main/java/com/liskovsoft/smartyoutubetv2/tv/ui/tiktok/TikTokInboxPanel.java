package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ImageSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

import java.text.DateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class TikTokInboxPanel extends LinearLayout {
    private static final int GUTTER = TikTokInboxHighlight.GUTTER_DP;
    private static final int ROW_HEIGHT = 64;

    private final List<TikTokInbox.Entry> entries;
    private final TikTokInboxFocus selection = new TikTokInboxFocus();
    private final ListView list;
    private final Button setup;
    private final TextView status;
    private final TextView count;
    private final TextView empty;
    private final GradientDrawable indicator = new GradientDrawable();
    private final Rows rows = new Rows();
    private final DateFormat dates = DateFormat.getDateInstance(DateFormat.MEDIUM);

    TikTokInboxPanel(Context context, List<TikTokInbox.Entry> entries, Runnable shareSetup,
                    Runnable focusTab, Consumer<TikTokInbox.Entry> open, Consumer<TikTokInbox.Entry> remove) {
        super(context);
        this.entries = entries;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.TOP);

        LinearLayout left = column();
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        left.setBackgroundResource(R.drawable.edify_tiktok_inbox_card);
        left.setPadding(dp(13), dp(13), dp(13), dp(13));
        LayoutParams leftParams = new LayoutParams(0, -2, 37);
        leftParams.setMarginEnd(dp(14));
        addView(left, leftParams);
        TextView link = text("Link Phone to TV", 16);
        link.setTypeface(null, Typeface.BOLD);
        link.setPadding(dp(4), 0, dp(4), 0);
        left.addView(link, new LayoutParams(-1, -2));

        ImageView illustration = new ImageView(context);
        illustration.setImageResource(R.drawable.edify_tiktok_share_illustration);
        illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        illustration.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams artwork = new LayoutParams(-1, dp(94));
        artwork.topMargin = dp(9);
        artwork.bottomMargin = dp(3);
        left.addView(illustration, artwork);
        TextView title = text("Share Setup", 21);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        left.addView(title);
        TextView intro = text("Send TikToks directly from your phone to this TV", 13);
        intro.setGravity(Gravity.CENTER);
        intro.setTextColor(0xffd3cfdf);
        left.addView(intro);

        status = pill("");
        status.setGravity(Gravity.CENTER_VERTICAL);
        indicator.setShape(GradientDrawable.OVAL);
        indicator.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        indicator.setGradientRadius(dp(5));
        indicator.setBounds(0, 0, dp(10), dp(10));
        status.setCompoundDrawablesRelative(indicator, null, null, null);
        status.setCompoundDrawablePadding(dp(6));
        LayoutParams statusParams = new LayoutParams(-2, -2);
        statusParams.topMargin = dp(7);
        statusParams.bottomMargin = dp(3);
        left.addView(status, statusParams);
        setup = new Button(context);
        String setupLabel = "Share Setup · Link Phone";
        SpannableString setupText = new SpannableString("  " + setupLabel);
        Drawable broadcast = ContextCompat.getDrawable(context, R.drawable.edify_tiktok_broadcast);
        broadcast.setBounds(0, 0, dp(16), dp(16));
        setupText.setSpan(new ImageSpan(broadcast), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        setup.setText(setupText);
        setup.setContentDescription(setupLabel);
        setup.setPadding(dp(GUTTER + 4), 0, dp(GUTTER + 4), 0);
        setup.setTypeface(null, Typeface.BOLD);
        setup.setTextSize(14);
        setup.setAllCaps(false);
        setup.setSingleLine();
        setup.setTextColor(0xffffffff);
        if (Build.VERSION.SDK_INT >= 21) setup.setStateListAnimator(null);
        setup.setBackground(TikTokInboxHighlight.background(context, android.R.attr.state_focused, true));
        setup.setOnClickListener(view -> shareSetup.run());
        left.addView(setup, new LayoutParams(-1, dp(53)));
        showReceiverStatus("Receiver stopped");

        LinearLayout right = column();
        addView(right, new LayoutParams(0, -1, 63));
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(GUTTER), 0, dp(GUTTER), 0);
        right.addView(header, new LayoutParams(-1, dp(38)));
        TextView heading = text("TikTok Inbox", 22);
        heading.setTypeface(null, Typeface.BOLD);
        header.addView(heading, new LayoutParams(0, -2, 1));
        count = pill("");
        header.addView(count);

        empty = text("No videos received yet. Open Share Setup to link your phone.", 14);
        empty.setPadding(dp(10), dp(10), dp(10), dp(10));
        right.addView(empty);
        list = new ListView(context) {
            @Override public boolean dispatchKeyEvent(KeyEvent event) {
                int key = event.getKeyCode();
                boolean above = key == KeyEvent.KEYCODE_DPAD_UP && getSelectedItemPosition() <= 0;
                if (!above && key != KeyEvent.KEYCODE_DPAD_LEFT) return super.dispatchKeyEvent(event);
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    remember(getSelectedItemPosition());
                    if (above) focusTab.run();
                    else setup.requestFocus();
                }
                return true;
            }
        };
        list.setSelector(new ColorDrawable(0));
        list.setDivider(new ColorDrawable(0));
        // Every row includes its own glow gutters. The viewport also has a little breathing room.
        list.setDividerHeight(0);
        list.setPadding(0, 0, 0, dp(4));
        list.setVerticalFadingEdgeEnabled(false);
        list.setVerticalScrollBarEnabled(false);
        list.setItemsCanFocus(false);
        list.setAdapter(rows);
        list.setOnItemClickListener((parent, view, position, id) -> {
            remember(position);
            open.accept(entries.get(position));
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            remember(position);
            remove.accept(entries.get(position));
            return true;
        });
        list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (list.hasFocus()) remember(position);
                highlightRows();
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {
                highlightRows();
            }
        });
        list.setOnFocusChangeListener((view, focused) -> highlightRows());
        setup.setOnKeyListener((view, key, event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_RIGHT && key != KeyEvent.KEYCODE_DPAD_UP) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (key == KeyEvent.KEYCODE_DPAD_UP) focusTab.run();
                else if (!entries.isEmpty()) focusInbox();
            }
            return true;
        });
        right.addView(list, new LayoutParams(-1, 0, 1));
        dataChanged(false);
    }

    static String receiverLabel(String state) {
        return "Listening".equals(state) ? "Ready to Receive" : state;
    }

    void showReceiverStatus(String state) {
        String label = receiverLabel(state);
        if (label.contentEquals(status.getText())) return;
        status.setText(label);
        boolean listening = "Listening".equals(state);
        status.setTextColor(listening ? 0xffbaf6d5 : 0xffefd8b3);
        status.setBackground(glass(listening ? 0x66376b60 : 0x66454c65,
                listening ? 0x4c9eebbd : 0x506f7e9d, 20));
        indicator.setColors(listening
                ? new int[]{0xffb5ffd9, 0xff72e7a9, 0x0072e7a9}
                : new int[]{0xffefd8b3, 0xffd4b98b, 0x00d4b98b});
    }

    void remember(String postId) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id.equals(postId)) {
                selection.remember(postId, i);
                return;
            }
        }
    }

    private void remember(int index) {
        if (index >= 0 && index < entries.size()) selection.remember(entries.get(index).id, index);
    }

    void rememberFocusedRow() {
        if (list.hasFocus()) remember(list.getSelectedItemPosition());
    }

    void dataChanged(boolean failed) {
        boolean hadListFocus = list.hasFocus();
        View selected = list.getSelectedView();
        int top = selected == null ? list.getPaddingTop() : selected.getTop();
        int position = selection.restore(entries);
        int size = entries.size();
        count.setText(getResources().getQuantityString(R.plurals.edify_tiktok_received_count, size, size));
        empty.setText(failed ? "TikTok inbox unavailable"
                : "No videos received yet. Open Share Setup to link your phone.");
        empty.setVisibility(failed || size == 0 ? VISIBLE : GONE);
        list.setVisibility(size == 0 ? GONE : VISIBLE);
        rows.updateIds();
        rows.notifyDataSetChanged();
        if (position >= 0) {
            remember(position);
            if (hadListFocus) {
                int available = list.getHeight() - list.getPaddingTop() - list.getPaddingBottom() - dp(ROW_HEIGHT);
                int offset = Math.max(0, Math.min(available, top - list.getPaddingTop()));
                list.setSelectionFromTop(position, offset);
            } else {
                list.setSelection(position);
            }
        } else if (hadListFocus) {
            setup.requestFocus();
        }
    }

    boolean focusFirstItem() {
        if (entries.isEmpty() || !list.isAttachedToWindow() || !list.isShown() || !list.isLaidOut()
                || list.isLayoutRequested() || list.getHeight() == 0 || list.getChildCount() == 0
                || !list.isEnabled() || !list.isFocusable()) return false;
        if (!list.requestFocus() && !(list.isInTouchMode() && list.requestFocusFromTouch())) return false;
        list.setSelection(0);
        remember(0);
        return true;
    }

    void focusInbox() {
        int position = selection.restore(entries);
        if (position < 0) {
            setup.requestFocus();
        } else {
            list.requestFocus();
            list.setSelection(position);
        }
    }

    private void highlightRows() {
        int selected = list.hasFocus() ? list.getSelectedItemPosition() : -1;
        for (int i = 0; i < list.getChildCount(); i++) {
            ((Row) list.getChildAt(i)).highlight(list.getFirstVisiblePosition() + i == selected);
        }
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(getContext());
        view.setOrientation(VERTICAL);
        return view;
    }

    private TextView text(String label, int size) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(0xffffffff);
        return view;
    }

    private TextView pill(String label) {
        TextView view = text(label, 12);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setPadding(dp(8), dp(3), dp(8), dp(3));
        view.setBackground(glass(0x664c5573, 0x527f8eb0, 20));
        return view;
    }

    private GradientDrawable glass(int fill, int border, int radius) {
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(fill);
        glass.setStroke(dp(1), border);
        glass.setCornerRadius(dp(radius));
        return glass;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class Rows extends BaseAdapter {
        private Map<String, Long> ids = new HashMap<>();
        private long nextId;

        void updateIds() {
            Map<String, Long> updated = new HashMap<>();
            for (TikTokInbox.Entry entry : entries) {
                Long id = ids.get(entry.id);
                updated.put(entry.id, id == null ? nextId++ : id.longValue());
            }
            ids = updated;
        }

        @Override public int getCount() { return entries.size(); }
        @Override public TikTokInbox.Entry getItem(int i) { return entries.get(i); }
        @Override public long getItemId(int i) {
            Long id = ids.get(getItem(i).id);
            return id == null ? -1L : id;
        }
        @Override public boolean hasStableIds() { return true; }

        @Override public View getView(int position, View recycled, ViewGroup parent) {
            Row row = recycled instanceof Row ? (Row) recycled : new Row();
            TikTokInbox.Entry entry = getItem(position);
            row.title.setText(entry.title());
            row.creator.setText(entry.attribution());
            row.date.setText(dates.format(new Date(entry.added)));
            boolean rebound = !entry.id.equals(row.boundId);
            row.boundId = entry.id;
            row.highlight(list.hasFocus() && list.getSelectedItemPosition() == position);
            if (rebound) row.jumpDrawablesToCurrentState();
            return row;
        }
    }

    private final class Row extends LinearLayout {
        final TextView title = text("", 14);
        final TextView creator = text("", 12);
        final TextView play = pill("Play");
        final TextView date = text("", 12);
        final ImageView tile;
        final Drawable quietTile = glass(0x89505b77, 0x718b9ab7, 30);
        final GradientDrawable focusedTile = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff58b3d2, 0xff7765bf});
        String boundId;

        Row() {
            super(TikTokInboxPanel.this.getContext());
            play.setVisibility(INVISIBLE);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(ROW_HEIGHT));
            setPadding(dp(GUTTER + 9), dp(GUTTER + 3), dp(GUTTER + 10), dp(GUTTER + 3));
            setBackground(TikTokInboxHighlight.background(getContext(), android.R.attr.state_activated, false));
            tile = new ImageView(getContext());
            tile.setScaleType(ImageView.ScaleType.CENTER);
            tile.setImageResource(R.drawable.edify_tiktok_inbox_play);
            tile.setBackground(quietTile);
            focusedTile.setShape(GradientDrawable.OVAL);
            focusedTile.setStroke(dp(1), 0xb0c9f4ff);
            tile.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(tile, new LayoutParams(dp(31), dp(31)));
            LinearLayout labels = column();
            labels.setPadding(dp(9), 0, dp(6), 0);
            title.setTypeface(null, Typeface.BOLD);
            title.setSingleLine();
            title.setEllipsize(TextUtils.TruncateAt.END);
            creator.setSingleLine();
            creator.setEllipsize(TextUtils.TruncateAt.END);
            creator.setTextColor(0xffbdc9df);
            labels.addView(title);
            labels.addView(creator);
            addView(labels, new LayoutParams(0, -2, 1));
            play.setFocusable(false);
            play.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(play);
            date.setSingleLine();
            date.setPadding(dp(7), 0, 0, 0);
            date.setGravity(Gravity.END);
            date.setTextColor(0xffbdc9df);
            addView(date);
        }

        void highlight(boolean focused) {
            if (isActivated() != focused) tile.setBackground(focused ? focusedTile : quietTile);
            setActivated(focused);
            play.setVisibility(focused ? VISIBLE : INVISIBLE);
        }
    }
}
