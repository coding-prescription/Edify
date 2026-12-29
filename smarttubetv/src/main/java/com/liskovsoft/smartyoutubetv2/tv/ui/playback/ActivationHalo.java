package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;

import java.util.WeakHashMap;

/** A display list in the window overlay, anchored to the control after each layout pass. */
final class ActivationHalo extends View implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private static final WeakHashMap<View, ActivationHalo> running = new WeakHashMap<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF outline = new RectF();
    private final RectF ring = new RectF();
    private final View button;
    private final ViewGroup root;
    private final float dp;
    private final int pad;

    static void start(View button) {
        if (!button.isEnabled() || !button.isAttachedToWindow() || !button.isShown()
                || !(button.getRootView() instanceof ViewGroup)) return;
        ActivationHalo prior = running.get(button);
        if (prior != null) prior.finish();
        new ActivationHalo(button);
    }

    private ActivationHalo(View button) {
        super(button.getContext());
        this.button = button;
        root = (ViewGroup) button.getRootView();
        dp = getResources().getDisplayMetrics().density;
        pad = (int) Math.ceil(8 * dp);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xffddecff);
        running.put(button, this);
        button.addOnAttachStateChangeListener(this);
        root.getOverlay().add(this);
        root.getViewTreeObserver().addOnPreDrawListener(this);
        onPreDraw();
        // Keep the feather static. Scale and fade the recorded drawing independently of layout.
        animate().scaleX(1 + 38 * dp / Math.max(1, outline.width() + 4 * dp))
                .scaleY(1 + 38 * dp / Math.max(1, outline.height() + 4 * dp))
                .alpha(0).setDuration(200).setInterpolator(new DecelerateInterpolator())
                .withEndAction(this::finish).start();
    }

    @Override public boolean onPreDraw() {
        if (!button.isShown() || button.getRootView() != root) {
            finish();
            return true;
        }
        outline.set(0, 0, button.getWidth(), button.getHeight());
        View child = button;
        while (child != root && child.getParent() instanceof View) {
            View parent = (View) child.getParent();
            if (!child.getMatrix().isIdentity()) child.getMatrix().mapRect(outline);
            outline.offset(child.getLeft() - parent.getScrollX(), child.getTop() - parent.getScrollY());
            child = parent;
        }
        int w = Math.round(outline.width()) + pad * 2, h = Math.round(outline.height()) + pad * 2;
        // Re-anchor after layout, independently of the animated render properties.
        int x = Math.round(outline.left) - pad, y = Math.round(outline.top) - pad;
        if (isLayoutRequested() || getWidth() != w || getHeight() != h) {
            layout(x, y, x + w, y + h);
        } else {
            offsetLeftAndRight(x - getLeft());
            offsetTopAndBottom(y - getTop());
        }
        // Request the next traversal even during a render-thread-only transition.
        root.postInvalidateOnAnimation(x, y, x + w, y + h);
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        float edge = pad - 2 * dp;
        ring.set(edge, edge, getWidth() - edge, getHeight() - edge);
        float radius = Math.min(ring.width(), ring.height()) / 2;
        for (int i = 1; i <= 8; i++) {
            paint.setStrokeWidth(i * dp);
            paint.setAlpha(16 - i);
            canvas.drawRoundRect(ring, radius, radius, paint);
        }
    }

    private void finish() {
        if (running.get(button) != this) return;
        running.remove(button);
        animate().cancel();
        button.removeOnAttachStateChangeListener(this);
        root.getViewTreeObserver().removeOnPreDrawListener(this);
        root.getOverlay().remove(this);
    }

    @Override public void onViewDetachedFromWindow(View view) { finish(); }
    @Override public void onViewAttachedToWindow(View view) {}
}
