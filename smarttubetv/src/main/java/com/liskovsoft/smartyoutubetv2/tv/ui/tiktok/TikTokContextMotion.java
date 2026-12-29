package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.PathInterpolator;

final class TikTokContextMotion {
    static final long DURATION_MS = 500;
    private final View panel;
    private ValueAnimator animator;
    private final int[] location = new int[2];
    private final int[] viewportLocation = new int[2];

    TikTokContextMotion(View panel) {
        this.panel = panel;
    }

    static float offscreenRight(int restingLeft, int viewportWidth) { return viewportWidth - restingLeft + 1f; }

    void cancel() {
        if (animator != null) animator.cancel();
        animator = null;
    }

    void move(boolean show, boolean wasInvisible) {
        cancel();
        View viewport = panel.getRootView();
        panel.getLocationInWindow(location);
        viewport.getLocationInWindow(viewportLocation);
        int left = Math.round(location[0] - viewportLocation[0] - panel.getTranslationX());
        float right = offscreenRight(left, viewport.getWidth());
        if (show && wasInvisible) {
            panel.setTranslationX(right);
            panel.setAlpha(0);
        }
        float alpha = panel.getAlpha();
        float targetAlpha = show ? 1 : 0;
        animate(panel.getTranslationX(), show ? 0 : right, DURATION_MS, fraction ->
                panel.setAlpha(alpha + (targetAlpha - alpha) * fraction), () -> {
            if (!show) panel.setVisibility(View.INVISIBLE);
        });
    }

    private void animate(float from, float to, long duration, Fraction update, Runnable done) {
        ValueAnimator next = ValueAnimator.ofFloat(0, 1);
        animator = next;
        next.setDuration(duration);
        next.setInterpolator(new PathInterpolator(.20f, .16f, .25f, 1));
        next.addUpdateListener(value -> {
            if (animator != next) return;
            float progress = (float) value.getAnimatedValue();
            panel.setTranslationX(from + (to - from) * progress);
            update.apply(progress);
            if (progress == 1f && animator == next) {
                animator = null;
                done.run();
            }
        });
        next.start();
    }

    private interface Fraction { void apply(float fraction); }
}
