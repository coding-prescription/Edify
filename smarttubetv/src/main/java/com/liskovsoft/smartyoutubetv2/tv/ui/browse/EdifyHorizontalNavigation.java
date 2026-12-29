package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokDestination;

final class EdifyHorizontalNavigation {
    static final int SEARCH = -1;
    private static final int[] SECTIONS = {SEARCH, MediaGroup.TYPE_HOME, BrowseSection.ID_LOCAL_LIKES,
            MediaGroup.TYPE_USER_PLAYLISTS};
    private static final int[] LABELS = {R.string.action_search, R.string.header_home,
            R.string.edify_local_liked_songs, R.string.header_playlists};

    private static final int[] ICONS = {R.drawable.edify_tab_search, R.drawable.edify_tab_home,
            R.drawable.edify_tab_likes, R.drawable.edify_tab_playlists};

    private final Button[] buttons = new Button[SECTIONS.length];
    private final LinearLayout tabs;
    private final TabIndicator indicator;
    private final SharedPreferences preferences;
    private EdifyTabOrder order;

    interface Actions {
        void onNavigationTabFocused(int section);
        void activateNavigation(int section);
        void focusHeaderEdge(boolean right);
        void focusAboveTabs();
        void enterActiveNavigation();
        boolean openHorizontalTabMenu(int section);
    }

    EdifyHorizontalNavigation(LayoutInflater inflater, View strip, Actions browse) {
        tabs = strip.findViewById(R.id.edify_navigation_tabs);
        indicator = new TabIndicator(tabs);
        strip.setBackgroundResource(R.drawable.edify_glass_navigation);
        int inset = Math.round(4 * strip.getResources().getDisplayMetrics().density);
        tabs.setPadding(inset, inset, inset, inset);
        preferences = strip.getContext().getSharedPreferences("edify_horizontal_navigation", Context.MODE_PRIVATE);
        order = new EdifyTabOrder(preferences.getString("tab_order", null), SECTIONS);
        for (int i = 0; i < buttons.length; i++) {
            int section = sectionAt(i);
            Button button = (Button) inflater.inflate(R.layout.edify_navigation_tab, tabs, false);
            button.setText(LABELS[i]);
            button.setBackgroundResource(R.drawable.edify_tab_base);
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(iconAt(i), 0, 0, 0);
            button.setTag(section);
            button.setOnFocusChangeListener((v, focused) -> {
                indicator.retarget();
                if (focused) browse.onNavigationTabFocused(section);
            });
            button.setOnClickListener(v -> browse.activateNavigation(section));
            button.setOnKeyListener((v, key, event) -> {
                boolean horizontal = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT;
                if (!horizontal && key != KeyEvent.KEYCODE_DPAD_UP && key != KeyEvent.KEYCODE_DPAD_DOWN) {
                    return false;
                }
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (horizontal) {
                        boolean rtl = tabs.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                        int index = tabs.indexOfChild(v);
                        int step = adjacentTab(index, key == KeyEvent.KEYCODE_DPAD_RIGHT, rtl) - index;
                        int next = index + step;
                        if (next >= 0 && next < tabs.getChildCount()) tabs.getChildAt(next).requestFocus();
                        else browse.focusHeaderEdge(key == KeyEvent.KEYCODE_DPAD_RIGHT);
                    } else if (key == KeyEvent.KEYCODE_DPAD_UP) {
                        browse.focusAboveTabs();
                    } else if (event.getRepeatCount() == 0) {
                        browse.enterActiveNavigation();
                    }
                }
                return true;
            });
            button.setOnLongClickListener(v -> browse.openHorizontalTabMenu(section));
            buttons[i] = button;
        }
        applyOrder();
        refreshPlaylistSlot();
    }

    void refreshPlaylistSlot() {
        Button slot = (Button) buttonFor(MediaGroup.TYPE_USER_PLAYLISTS);
        boolean tiktok = TikTokDestination.replacesPlaylists(slot.getContext());
        slot.setText(R.string.header_playlists);
        slot.setContentDescription(null);
        indicator.special(tiktok ? slot : null);
        slot.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.edify_tab_playlists, 0, 0, 0);
        ViewGroup.LayoutParams size = slot.getLayoutParams();
        size.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        if (tiktok) {
            slot.setText(R.string.edify_tiktok_tab);
            slot.setContentDescription(slot.getResources().getText(R.string.edify_tiktok_tab));
            slot.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.edify_tab_tiktok, 0, 0, 0);
        }
        slot.setLayoutParams(size);
    }

    boolean canMove(int section, boolean right) {
        return order.canMove(section, step(right), null);
    }

    boolean move(int section, boolean right) {
        if (!order.move(section, step(right), null)) return false;
        applyOrder();
        preferences.edit().putString("tab_order", order.serialize()).apply();
        return true;
    }

    private int step(boolean right) {
        return adjacentTab(0, right, tabs.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
    }

    void reloadOrder() {
        EdifyTabOrder saved = new EdifyTabOrder(preferences.getString("tab_order", null), SECTIONS);
        if (order.serialize().equals(saved.serialize())) return;
        order = saved;
        applyOrder();
    }

    private void applyOrder() {
        tabs.removeAllViews();
        for (int i = 0; i < buttons.length; i++) tabs.addView(buttonFor(order.at(i)));
    }

    void update(int activeSection) {
        for (int i = 0; i < buttons.length; i++) {
            buttons[i].setSelected(SECTIONS[i] == activeSection);
        }
    }

    View buttonFor(int section) {
        for (int i = 0; i < buttons.length; i++) {
            if (SECTIONS[i] == section) return buttons[i];
        }
        return buttonFor(MediaGroup.TYPE_HOME);
    }

    static boolean canEnter(int activeSection) {
        return activeSection >= 0;
    }

    static int adjacentTab(int index, boolean right, boolean rtl) {
        return index + (right != rtl ? 1 : -1);
    }

    View physicalEdge(boolean right) {
        boolean rtl = tabs.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        return tabs.getChildAt(right != rtl ? tabs.getChildCount() - 1 : 0);
    }

    static int iconAt(int index) {
        return ICONS[index];
    }

    static int tabCount() {
        return SECTIONS.length;
    }

    static int sectionAt(int index) {
        return SECTIONS[index];
    }

    static boolean isPrimary(int section) {
        for (int id : SECTIONS) {
            if (id == section) return section != SEARCH;
        }
        return false;
    }
}
