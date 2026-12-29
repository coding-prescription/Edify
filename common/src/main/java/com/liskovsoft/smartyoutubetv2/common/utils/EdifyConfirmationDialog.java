package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.R;

/** A centered confirmation for Edify's library deletes. Only the confirm button writes data. */
public final class EdifyConfirmationDialog {
    private EdifyConfirmationDialog() {}

    public static Dialog show(Context context, CharSequence title, CharSequence detail,
                              int confirmLabel, Runnable onConfirm) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(false);
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 24);
        panel.setPadding(pad, pad, pad, dp(context, 20));
        panel.setBackground(surface(context, 0xff202631, 0xff515a68, 16));

        TextView heading = label(context, title, 22);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        panel.addView(heading);
        if (detail != null) {
            TextView subtitle = label(context, detail, 16);
            subtitle.setTextColor(0xffbac4d2);
            subtitle.setMaxLines(2);
            subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
            subtitle.setPadding(0, dp(context, 8), 0, 0);
            panel.addView(subtitle);
        }

        LinearLayout actions = new LinearLayout(context);
        actions.setPadding(0, dp(context, 20), 0, 0);
        Button undo = button(context, R.string.edify_confirmation_undo);
        Button confirm = button(context, confirmLabel);
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, dp(context, 44), 1f);
        left.setMarginEnd(dp(context, 12));
        actions.addView(undo, left);
        actions.addView(confirm, new LinearLayout.LayoutParams(0, dp(context, 44), 1f));
        panel.addView(actions);

        undo.setOnClickListener(v -> dialog.cancel());
        confirm.setOnClickListener(v -> {
            if (!confirm.isEnabled()) return;
            confirm.setEnabled(false);
            dialog.dismiss();
            onConfirm.run();
        });

        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.CENTER);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(.58f);
        }
        dialog.show();
        if (window != null) {
            int maxWidth = context.getResources().getDisplayMetrics().widthPixels - 2 * pad;
            window.setLayout(Math.min(dp(context, 380), Math.max(1, maxWidth)), -2);
        }
        undo.requestFocus();
        return dialog;
    }

    private static TextView label(Context context, CharSequence text, int size) {
        TextView view = new TextView(context);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(Color.WHITE);
        view.setTextSize(size);
        view.setText(text);
        return view;
    }

    private static Button button(Context context, int text) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextColor(ColorStateList.valueOf(Color.WHITE));
        button.setAllCaps(false);
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, surface(context, 0xff333d4c, 0xffecd3a7, 10));
        background.addState(new int[0], surface(context, 0xff29313f, 0xff515a68, 10));
        button.setBackground(background);
        return button;
    }

    private static GradientDrawable surface(Context context, int fill, int stroke, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(context, radius));
        background.setStroke(dp(context, 1), stroke);
        return background;
    }

    private static int dp(Context context, int size) {
        return Math.round(size * context.getResources().getDisplayMetrics().density);
    }
}
