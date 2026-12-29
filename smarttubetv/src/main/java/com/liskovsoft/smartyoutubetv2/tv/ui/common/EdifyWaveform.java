package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.os.SystemClock;

/** A decorative waveform using one animator for each visible, playing indicator. */
public final class EdifyWaveform extends View {
    private static final int[] REST_HEIGHTS = {2, 8, 14, 6, 2};
    private final Rect visibleBounds = new Rect();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final long TRANSITION_MS = 300;
    private static final long CYCLE_MS = 1000;
    private final Runnable frame = this::animateFrame;
    private boolean moving;
    private boolean framePending;
    private float phase;
    private float amplitude;
    private float startAmplitude;
    private long transitionStart;
    private long lastFrame;

    public EdifyWaveform(Context context, AttributeSet attrs) {
        super(context, attrs);
        initialize(0xffbc98ff);
    }

    public EdifyWaveform(Context context, int color) {
        super(context);
        initialize(color);
    }

    private void initialize(int color) {
        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);

    }

    public void setMoving(boolean moving) {
        if (this.moving != moving) {
            long now = SystemClock.uptimeMillis();
            sample(now);
            startAmplitude = amplitude;
            transitionStart = now;
            lastFrame = now;
            this.moving = moving;
        }
        updateMotion();
    }

    boolean isMoving() {
        return moving && framePending;
    }

    private void updateMotion() {
        boolean enabled = android.os.Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled();
        if (!enabled || !isAttachedToWindow() || !isShown() || getWindowVisibility() != VISIBLE
                || !getLocalVisibleRect(visibleBounds)) {
            stopFrames();
            amplitude = enabled ? 0f : moving ? 1f : 0f;
            startAmplitude = amplitude;
            transitionStart = lastFrame = SystemClock.uptimeMillis();
            invalidate();
        } else if (!framePending && (moving || amplitude > 0f)) {
            framePending = true;
            postOnAnimation(frame);
        }
    }

    private void animateFrame() {
        framePending = false;
        sample(SystemClock.uptimeMillis());
        invalidate();
        updateMotion();
    }

    private void sample(long now) {
        if (moving && lastFrame != 0) phase = (phase + (now - lastFrame) / (float) CYCLE_MS) % 1f;
        lastFrame = now;
        float elapsed = Math.min(1f, (now - transitionStart) / (float) TRANSITION_MS);
        float eased = elapsed * elapsed * (3f - 2f * elapsed);
        float target = moving ? 1f : 0f;
        amplitude = elapsed >= 1f ? target : startAmplitude + (target - startAmplitude) * eased;
    }

    private void stopFrames() {
        removeCallbacks(frame);
        framePending = false;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        updateMotion();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateMotion();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (frame != null) updateMotion();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (frame != null) updateMotion();
    }

    @Override protected void onDetachedFromWindow() {
        stopFrames();
        amplitude = startAmplitude = 0f;
        transitionStart = lastFrame = SystemClock.uptimeMillis();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float xScale = getWidth() / 14f;
        float yScale = getHeight() / 16f;
        paint.setStrokeWidth(1.4f * xScale);
        paint.setAlpha(Math.round(255 * (1f - amplitude)));
        canvas.drawLine(xScale, 8 * yScale, 13 * xScale, 8 * yScale, paint);
        paint.setAlpha(Math.round(255 * amplitude));
        if (amplitude == 0f) return;
        for (int bar = 0; bar < REST_HEIGHTS.length; bar++) {
            float height = amplitude * (2f + REST_HEIGHTS[bar]
                    * (.45f + .37f * (float) Math.sin(2 * Math.PI * (phase + .21f * bar))));
            float x = (1 + 3 * bar) * xScale;
            canvas.drawLine(x, (8 - height / 2) * yScale, x, (8 + height / 2) * yScale, paint);
        }
    }
}
