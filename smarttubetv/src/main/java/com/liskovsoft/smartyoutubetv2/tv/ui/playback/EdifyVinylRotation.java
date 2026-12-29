package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.LinearInterpolator;

final class EdifyVinylRotation {
    private ObjectAnimator animation;

    static boolean visible(boolean resumed, boolean behindMenu, boolean shown, boolean windowVisible) {
        return (resumed || behindMenu) && shown && windowVisible;
    }

    void update(View record, boolean moving) {
        if (!moving && animation != null) {
            animation.cancel();
            animation = null;
        } else if (moving && animation == null) {
            float angle = record.getRotation() % 360f;
            animation = ObjectAnimator.ofFloat(record, View.ROTATION, angle, angle + 360f);
            animation.setInterpolator(new LinearInterpolator());
            animation.setDuration(9000);
            animation.setRepeatCount(ValueAnimator.INFINITE);
            animation.start();
        }
    }
}
