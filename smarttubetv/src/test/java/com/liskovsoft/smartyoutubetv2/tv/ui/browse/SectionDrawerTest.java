package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SectionDrawerTest {
    @Test public void openingTabSuppliesTitleAndDisplayedActionsDispatchOnce() {
        Activity host = Robolectric.buildActivity(Activity.class).setup().get();
        Button tab = new Button(host);
        tab.setText("TikTok");
        tab.setFocusableInTouchMode(true);
        tab.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.edify_tab_tiktok, 0, 0, 0);
        host.setContentView(tab);
        SectionDrawer drawer = new SectionDrawer(tab);
        int[] calls = {0, 0};
        drawer.appendSingleButton(UiOptionItem.from("Inbox", option -> calls[0]++));
        drawer.appendSingleButton(UiOptionItem.from("Share setup", option -> calls[1]++));
        drawer.showDialog("Playlists", tab::requestFocus);
        Dialog dialog = ShadowDialog.getLatestDialog();
        View root = dialog.getWindow().getDecorView();
        assertNotNull(find(root, "TikTok"));
        assertNotNull(find(root, "Section Controls · 2 actions"));
        View card = find(root, "Share setup");
        while (!card.isClickable()) card = (View) card.getParent();
        card.performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertArrayEquals(new int[]{0, 1}, calls);
        assertFalse(dialog.isShowing());
        assertTrue(tab.hasFocus());
    }

    private static View find(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = find(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }
}
