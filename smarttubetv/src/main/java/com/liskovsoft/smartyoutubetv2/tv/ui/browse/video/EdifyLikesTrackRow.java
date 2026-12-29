package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyFocusTransition;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyFocusGlow;

/** The 56 dp surface sits inside a fixed gutter shared by the resting shadow and focus glow. */
public final class EdifyLikesTrackRow extends LinearLayout {
    private static final int RADIUS_DP = 10;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF surface = new RectF();
    private final RectF drawing = new RectF();
    private final EdifyFocusGlow glow;
    private final EdifyFocusTransition transition;
    private final float density;
    private final int inset;
    private final int fill;
    private final int focusedFill;
    private final int border;
    private boolean movingLike;

    void setMovingLike(boolean active) {
        if (movingLike == active) return;
        movingLike = active;
        setTranslationZ(active ? 3 * density : 0);
        invalidate();
    }

    public EdifyLikesTrackRow(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        inset = glowInset(density);
        glow = new EdifyFocusGlow(context, RADIUS_DP);
        transition = new EdifyFocusTransition(this);
        fill = ContextCompat.getColor(context, R.color.edify_glass_surface);
        focusedFill = ContextCompat.getColor(context, R.color.edify_glass_surface_focused);
        border = ContextCompat.getColor(context, R.color.edify_glass_border);
        if (android.os.Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false);
        setWillNotDraw(false);
    }

    static int glowInset(float density) {
        // Keep the outermost antialiased sample inside the row at fractional TV densities.
        return (int) Math.ceil(EdifyFocusGlow.SPREAD_DP * density) + 1;
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        surface.set(inset, inset, width - inset, height - inset);
    }

    @Override protected void onDraw(Canvas canvas) {
        float radius = RADIUS_DP * density;
        paint.setStyle(Paint.Style.FILL);
        for (int ring = 3; ring > 0; ring--) {
            float spread = ring * density;
            drawing.set(surface);
            drawing.inset(-spread, -spread);
            paint.setColor((0x22 - ring * 6) << 24);
            canvas.drawRoundRect(drawing, radius + spread, radius + spread, paint);
        }
        paint.setColor(movingLike ? 0xb3406c96 : isFocused() ? focusedFill : fill);
        canvas.drawRoundRect(surface, radius, radius, paint);
        if (!isFocused()) {
            float half = density / 2f;
            drawing.set(surface);
            drawing.inset(half, half);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(border);
            paint.setStrokeWidth(density);
            canvas.drawRoundRect(drawing, RADIUS_DP * density - half, RADIUS_DP * density - half, paint);
        }
        glow.draw(canvas, surface.left, surface.top, surface.right, surface.bottom,
                transition.opacity(), isFocused());
        if (movingLike) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xffa6e5ff);
            paint.setStrokeWidth(2 * density);
            canvas.drawRoundRect(surface, RADIUS_DP * density, RADIUS_DP * density, paint);
        }
    }

    /** A short, fading edge behind a translating row. Text and album art stay sharp. */
    static final class MoveTrail extends RecyclerView.ItemDecoration {
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override public void onDraw(Canvas canvas, RecyclerView parent, RecyclerView.State state) {
            if (!parent.isAnimating()) return;
            for (int i = 0; i < parent.getChildCount(); i++) {
                android.view.View child = parent.getChildAt(i);
                float shift = child.getTranslationY();
                if (Math.abs(shift) < 1) continue;
                EdifyLikesTrackRow row = child.findViewById(R.id.edify_local_song);
                if (row == null || !row.movingLike) continue;
                float dp = row.density;
                float step = Math.signum(shift) * Math.min(dp, Math.abs(shift) / 12);
                edge.setStyle(Paint.Style.STROKE);
                edge.setStrokeWidth(dp * 1.5f);
                edge.setColor(0xffa6e5ff);
                canvas.save();
                canvas.translate(child.getX(), child.getY());
                for (int layer = 1; layer <= 5; layer++) {
                    canvas.translate(0, step);
                    edge.setAlpha(7 * (6 - layer));
                    canvas.drawRoundRect(row.surface, dp * RADIUS_DP, dp * RADIUS_DP, edge);
                }
                canvas.restore();
            }
        }
    }

    void resetGlow() {
        transition.reset(false);
    }

    @Override protected void onDetachedFromWindow() {
        resetGlow();
        super.onDetachedFromWindow();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        transition.reset(isFocused());
    }

    @Override protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        transition.setFocused(focused);
        invalidate();
    }
}
