package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Retargetable opacity for a view's existing focus shadow. */
public final class EdifyFocusTransition {
    private final View owner;
    private final ValueAnimator animation = ValueAnimator.ofFloat(0f, 1f);
    private float opacity;

    public EdifyFocusTransition(View owner) {
        this.owner = owner;
        animation.setDuration(160);
        animation.setInterpolator(new DecelerateInterpolator());
        animation.addUpdateListener(value -> {
            opacity = (float) value.getAnimatedValue();
            owner.invalidate();
        });
    }

    public void setFocused(boolean focused) {
        animation.cancel();
        float target = focused ? 1f : 0f;
        if (!owner.isAttachedToWindow()) {
            reset(focused);
        } else if (opacity != target) {
            animation.setFloatValues(opacity, target);
            animation.start();
        }
    }

    public void reset(boolean focused) {
        animation.cancel();
        opacity = focused ? 1f : 0f;
        owner.invalidate();
    }

    public float opacity() {
        return opacity;
    }
}
