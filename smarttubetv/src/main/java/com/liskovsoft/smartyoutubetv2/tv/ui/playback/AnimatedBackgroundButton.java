package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

/** One focus target with a purely decorative, retargetable switch. */
final class AnimatedBackgroundButton extends TextView {
    static final int OFF = 0xff454950, ON = 0xff3478f6;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArgbEvaluator colors = new ArgbEvaluator();
    private ValueAnimator animator;
    private float progress;
    private boolean checked;
    private boolean initialized;

    AnimatedBackgroundButton(Context context) { super(context); setTextSize(13); setTextColor(0xfff2f4f8); }

    void setChecked(boolean enabled) {
        if (initialized && checked == enabled) return;
        checked = enabled;
        if (animator != null) animator.cancel();
        if (!initialized || !isShown() || !isAttachedToWindow()) {
            progress = enabled ? 1 : 0;
        } else {
            animator = ValueAnimator.ofFloat(progress, enabled ? 1 : 0);
            animator.setDuration(280);
            animator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            animator.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
            animator.start();
        }
        initialized = true;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float dp = getResources().getDisplayMetrics().density;
        float left = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 10 * dp : getWidth() - 46 * dp;
        float top = getHeight() / 2f - 10 * dp;
        paint.setColor((int) colors.evaluate(progress, OFF, ON));
        canvas.drawRoundRect(left, top, left + 36 * dp, top + 20 * dp, 10 * dp, 10 * dp, paint);
        paint.setColor(0xffffffff);
        float t = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 - progress : progress;
        canvas.drawCircle(left + (10 + 16 * t) * dp, top + 10 * dp, 7.5f * dp, paint);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Switch");
        info.setCheckable(true); info.setChecked(checked);
    }
    @Override protected void onVisibilityChanged(android.view.View v, int visibility) {
        super.onVisibilityChanged(v, visibility);
        if (visibility != VISIBLE && animator != null) animator.end();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && animator != null) animator.end();
    }
    @Override protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        progress = checked ? 1 : 0;
        super.onDetachedFromWindow();
    }
}
