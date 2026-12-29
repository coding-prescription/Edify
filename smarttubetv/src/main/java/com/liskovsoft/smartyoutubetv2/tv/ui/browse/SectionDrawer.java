package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/** A window scoped to the tab gesture. Options retain the presenter's original callbacks. */
final class SectionDrawer extends AppDialogPresenter {
    private final Button tab;
    private final List<OptionItem> actions = new ArrayList<>();
    private Dialog dialog;

    SectionDrawer(Button tab) {
        super(tab.getContext());
        this.tab = tab;
    }

    @Override public void appendSingleButton(OptionItem option) { actions.add(option); }
    @Override public boolean isEmpty() { return actions.isEmpty(); }
    @Override public void closeDialog() { if (dialog != null) dialog.dismiss(); }

    private int dp(float value) { return Math.round(value * tab.getResources().getDisplayMetrics().density); }

    private GradientDrawable glass(int color, int edge, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        shape.setStroke(dp(1), edge);
        return shape;
    }

    private TextView text(CharSequence label, int size, int color) {
        TextView view = new TextView(tab.getContext());
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(tab.getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    @Override public void showDialog(CharSequence ignored, Runnable onFinish) {
        if (tab.getWindowToken() == null) return;
        Context context = tab.getContext();
        dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = column();
        panel.setPadding(dp(14), dp(16), dp(14), dp(12));
        GradientDrawable background = glass(0xee202638, 0x708c99cc, 21);
        panel.setBackground(background);
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(context);
        Drawable source = tab.getCompoundDrawablesRelative()[0];
        if (source != null && source.getConstantState() != null)
            icon.setImageDrawable(source.getConstantState().newDrawable().mutate());
        icon.setPadding(dp(9), dp(9), dp(9), dp(9));
        icon.setBackground(glass(0x99454e69, 0x557e8bad, 11));
        header.addView(icon, dp(40), dp(40));
        LinearLayout labels = column();
        labels.setPadding(dp(10), 0, 0, 0);
        TextView title = text(tab.getText(), 20, -1);
        title.setTypeface(null, Typeface.BOLD);
        labels.addView(title);
        labels.addView(text(context.getResources().getQuantityString(R.plurals.edify_section_actions,
                actions.size(), actions.size()), 12, 0xffbac2de));
        header.addView(labels);
        panel.addView(header);
        View line = new View(context);
        line.setBackgroundColor(0x507e8bad);
        LinearLayout.LayoutParams divider = new LinearLayout.LayoutParams(-1, dp(1));
        divider.setMargins(0, dp(12), 0, dp(4));
        panel.addView(line, divider);
        ScrollView scroll = new ScrollView(context);
        LinearLayout list = column();
        list.setClipToPadding(false);
        list.setClipChildren(false);
        list.setPadding(dp(5), dp(3), dp(5), dp(6));
        for (OptionItem action : actions) addCard(list, action);
        scroll.addView(list);
        panel.addView(scroll);
        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(0));
        window.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        WindowManager.LayoutParams attrs = window.getAttributes();
        attrs.width = Math.round(tab.getRootView().getWidth() * .36f);
        attrs.height = tab.getRootView().getHeight() - dp(24);
        attrs.x = dp(12);
        attrs.dimAmount = .43f;
        attrs.windowAnimations = R.style.EdifySectionSlide;
        window.setAttributes(attrs);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        if (Build.VERSION.SDK_INT >= 31 && window.getWindowManager().isCrossWindowBlurEnabled()) {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(memory);
            if (!am.isLowRamDevice() && memory.totalMem > 2L * 1024 * 1024 * 1024) {
                window.setBackgroundDrawable(glass(0xaa202638, 0, 21));
                background.setColor(0x88202638);
                window.setBackgroundBlurRadius(dp(12));
            }
        }
        dialog.setOnDismissListener(d -> { if (onFinish != null) onFinish.run(); });
        dialog.show();
        if (list.getChildCount() > 0) list.getChildAt(0).requestFocus();
    }

    static int defaultActionIcon(Context context, CharSequence title) {
        return context.getText(R.string.edify_tiktok_replace_tiktoks).equals(title)
                ? R.drawable.edify_tab_tiktok : R.drawable.edify_section_options;
    }

    private void addCard(LinearLayout list, OptionItem action) {
        Context context = tab.getContext();
        CharSequence title = action.getTitle();
        int icon = defaultActionIcon(context, title);
        String trailing = "";
        String description = null;
        if (context.getText(R.string.return_to_background_video).equals(title)) {
            icon = R.drawable.edify_section_video;
            description = title.toString();
            title = context.getText(R.string.edify_return_video);
            trailing = "›";
        } else if (context.getText(R.string.refresh_section).equals(title)) {
            icon = R.drawable.edify_section_refresh;
            title = context.getText(R.string.edify_section_refresh);
            trailing = context.getString(R.string.edify_section_sync);
        } else if (context.getText(R.string.edify_move_section_left).equals(title)) {
            icon = R.drawable.edify_section_left;
            title = context.getText(R.string.edify_section_left);
        } else if (context.getText(R.string.edify_move_section_right).equals(title)) {
            icon = R.drawable.edify_section_right;
            title = context.getText(R.string.edify_section_right);
        }
        LinearLayout card = new LinearLayout(context);
        card.setFocusable(true);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(9), dp(6), dp(9), dp(6));
        TransitionDrawable surface = new TransitionDrawable(new Drawable[]{
                glass(0xb530374a, 0x4c8391af, 12), glass(0xfa454e69, 0xffbcc5ff, 12)});
        surface.setCrossFadeEnabled(true);
        card.setBackground(surface);
        if (Build.VERSION.SDK_INT >= 28) {
            card.setOutlineAmbientShadowColor(0xffa6adff);
            card.setOutlineSpotShadowColor(0xffaa90ff);
        }
        card.setOnFocusChangeListener((v, focus) -> {
            if (focus) surface.startTransition(120); else surface.reverseTransition(120);
            if (Build.VERSION.SDK_INT >= 21) {
                v.animate().translationZ(focus ? dp(5) : 0).setDuration(120).start();
            }
        });
        card.setOnClickListener(v -> {
            closeDialog();
            action.onSelect(true);
        });
        ImageView badge = new ImageView(context);
        badge.setImageResource(icon);
        badge.setPadding(dp(6), dp(6), dp(6), dp(6));
        badge.setBackground(glass(0x88586683, 0x557e8bad, 8));
        card.addView(badge, dp(30), dp(30));
        LinearLayout labels = column();
        labels.setPadding(dp(9), 0, dp(3), 0);
        labels.addView(text(title, 15, -1));
        if (description != null) labels.addView(text(description, 11, 0xffc4cce2));
        card.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        if (!trailing.isEmpty()) card.addView(text(trailing, 12, 0xffc4cce2));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(7);
        card.setMinimumHeight(dp(50));
        list.addView(card, size);
    }
}
