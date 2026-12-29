package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewGroup;

/** One moving rim in strip coordinates. HorizontalScrollView scrolls the strip and rim together. */
final class TabIndicator extends Drawable implements View.OnAttachStateChangeListener, Choreographer.FrameCallback {
    // Closed-form underdamped response. First peak at 157 ms, 4.3% overshoot.
    static final class Spring {
        float value, velocity, target;

        void snap(float v) {
            value = target = v;
            velocity = 0;
        }

        void advance(double seconds) {
            double x = value - target;
            double decay = Math.exp(-20 * seconds);
            double cos = Math.cos(20 * seconds), sin = Math.sin(20 * seconds);
            value = target + (float) (decay * (x * cos + (velocity / 20 + x) * sin));
            velocity = (float) (decay * (velocity * cos - (velocity + 40 * x) * sin));
        }
    }

    private final Spring left = new Spring(), top = new Spring(), width = new Spring(), height = new Spring();
    private final Spring color = new Spring(), opacity = new Spring();
    private final Spring[] springs = {left, top, width, height, color, opacity};
    private final ViewGroup tabs;
    private final float dp;
    private final RectF pill = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final LinearGradient gradient = new LinearGradient(0, 0, 1, 0,
            new int[]{0xff52f5f5, 0xff9dbbf9, 0xffff6494}, null, Shader.TileMode.CLAMP);
    private final Choreographer frames = Choreographer.getInstance();
    private View special;
    private long last, elapsed;
    private boolean scheduled;

    TabIndicator(ViewGroup tabs) {
        this.tabs = tabs;
        dp = tabs.getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.STROKE);
        tabs.addOnAttachStateChangeListener(this);
        tabs.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            setBounds(0, 0, r - l, b - t);
            retarget();
        });
        if (tabs.isAttachedToWindow()) onViewAttachedToWindow(tabs);
    }

    void special(View tab) {
        special = tab;
        retarget();
    }

    void retarget() {
        if (!tabs.isAttachedToWindow()) return;
        View target = tabs.getFocusedChild();
        if (target == null || !target.isFocused() || target.getWidth() == 0) {
            if (opacity.target == 0) return;
            opacity.target = 0;
        } else {
            float tint = target == special ? 1 : 0;
            if (opacity.target == 1 && left.target == target.getLeft() && top.target == target.getTop()
                    && width.target == target.getWidth() && height.target == target.getHeight() && color.target == tint) return;
            left.target = target.getLeft();
            top.target = target.getTop();
            width.target = target.getWidth();
            height.target = target.getHeight();
            color.target = tint;
            if (opacity.value == 0 && !scheduled) settle();
            opacity.target = 1;
        }
        elapsed = 0;
        if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) {
            settle();
            invalidateSelf();
        } else if (!scheduled) {
            scheduled = true;
            last = 0;
            frames.postFrameCallback(this);
        }
    }

    private void settle() {
        for (Spring spring : springs) spring.snap(spring.target);
    }

    @Override public void doFrame(long now) {
        long dt = last == 0 ? 16000000L : Math.max(0, now - last);
        last = now;
        elapsed += dt;
        if (elapsed >= 320000000L) {
            settle();
            scheduled = false;
        } else {
            for (Spring spring : springs) spring.advance(dt * 1e-9);
            frames.postFrameCallback(this);
        }
        invalidateSelf();
    }

    private static float unit(float f) { return Math.min(1, Math.max(0, f)); }

    @Override public void draw(Canvas canvas) {
        float alpha = unit(opacity.value), tint = unit(color.value);
        if (alpha == 0 || width.value <= 0) return;
        pill.set(left.value, top.value, left.value + width.value, top.value + height.value);
        // Keep even the overshooting rim inside the strip's reserved horizontal margins.
        if (pill.left < 4 * dp) pill.offset(4 * dp - pill.left, 0);
        if (pill.right > tabs.getWidth() - 4 * dp) pill.offset(tabs.getWidth() - 4 * dp - pill.right, 0);
        pill.inset(.5f * dp, .5f * dp);
        float radius = pill.height() / 2;
        paint.setShader(null);
        paint.setColor(0xffecd3a7);
        paint.setStrokeWidth(dp);
        paint.setAlpha(Math.round(255 * alpha * (1 - tint)));
        canvas.drawRoundRect(pill, radius, radius, paint);
        if (tint <= 0) return;
        matrix.setScale(pill.width(), 1);
        matrix.postTranslate(pill.left, 0);
        gradient.setLocalMatrix(matrix);
        paint.setShader(gradient);
        for (int i = 8; i >= 1; i--) {
            paint.setStrokeWidth(i * dp);
            paint.setAlpha(Math.round(alpha * tint * (i == 1 ? 215 : 42 - 4 * i)));
            canvas.drawRoundRect(pill, radius, radius, paint);
        }
    }

    @Override public void onViewAttachedToWindow(View view) {
        setBounds(0, 0, tabs.getWidth(), tabs.getHeight());
        tabs.getOverlay().add(this);
        retarget();
    }

    @Override public void onViewDetachedFromWindow(View view) {
        frames.removeFrameCallback(this);
        scheduled = false;
        opacity.snap(0);
        tabs.getOverlay().remove(this);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
