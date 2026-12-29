package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

/** Editor focus drives scale. ViewPropertyAnimator retargets current properties. */
final class SearchActivation {
    static final long DURATION = 430;
    private final View field, secondary;
    private boolean focused;
    private float targetScale = 1;

    SearchActivation(View field, View secondary) { this.field = field; this.secondary = secondary; }

    void setFocused(boolean value) {
        float scale = 1;
        if (value && field.getWidth() > 0 && field.getParent() instanceof android.view.ViewGroup) {
            android.view.ViewGroup parent = (android.view.ViewGroup) field.getParent();
            float left = parent.getPaddingLeft(), right = parent.getWidth() - parent.getPaddingRight();
            for (int i = 0; i < parent.getChildCount(); i++) {
                View sibling = parent.getChildAt(i);
                if (sibling == field || sibling.getVisibility() != View.VISIBLE) continue;
                if (sibling.getRight() <= field.getLeft()) left = Math.max(left, sibling.getRight());
                if (sibling.getLeft() >= field.getRight()) right = Math.min(right, sibling.getLeft());
            }
            float gap = 7 * field.getResources().getDisplayMetrics().density;
            scale = safeScale(field.getWidth(), Math.min(field.getLeft() - left, right - field.getRight()) - gap);
        }
        if (focused == value && scale == targetScale) return;
        focused = value;
        targetScale = scale;
        field.animate().cancel();
        secondary.animate().cancel();
        field.animate().scaleX(scale).scaleY(value ? 1.06f : 1)
                .setDuration(DURATION).setInterpolator(new AccelerateDecelerateInterpolator()).start();
        secondary.animate().alpha(value ? .68f : 1)
                .translationY(value ? 10 * field.getResources().getDisplayMetrics().density : 0)
                .setDuration(DURATION).setInterpolator(new AccelerateDecelerateInterpolator()).start();
    }

    static float safeScale(float width, float clearance) {
        return width <= 0 ? 1 : Math.min(1.06f, 1 + 2 * Math.max(0, clearance) / width);
    }

    void close() {
        focused = false;
        targetScale = 1;
        field.animate().cancel(); secondary.animate().cancel();
        field.setScaleX(1); field.setScaleY(1);
        secondary.setAlpha(1); secondary.setTranslationY(0);
    }
}
