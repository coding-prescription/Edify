package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Four inexpensive translucent contours supply an ambient white halo without live blur. */
final class SearchPill extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF shape = new RectF();
    private final float dp;
    private int alpha = 255;
    private boolean focused;
    SearchPill(Resources resources) { dp = resources.getDisplayMetrics().density; }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float radius = b.height() / 2f;
        for (int i = 4; i > 0; i--) {
            float spread = i * 1.3f * dp;
            shape.set(b.left - spread, b.top - spread, b.right + spread, b.bottom + spread);
            paint.setColor(Color.argb(alpha * (6 - i) / (focused ? 55 : 100), 240, 246, 255));
            c.drawRoundRect(shape, radius + spread, radius + spread, paint);
        }
        shape.set(b);
        paint.setColor(Color.argb(alpha, 248, 250, 253));
        c.drawRoundRect(shape, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(focused ? 3 * dp : dp);
        paint.setColor(focused ? 0xff29231d : Color.argb(alpha, 255, 255, 255));
        shape.inset(paint.getStrokeWidth() / 2, paint.getStrokeWidth() / 2);
        c.drawRoundRect(shape, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }
    @Override public boolean isStateful() { return true; }
    @Override protected boolean onStateChange(int[] states) {
        boolean next = false;
        for (int state : states) if (state == android.R.attr.state_focused) next = true;
        if (next == focused) return false;
        focused = next; invalidateSelf(); return true;
    }
    @Override public void setAlpha(int value) { alpha = value; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter value) { paint.setColorFilter(value); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
