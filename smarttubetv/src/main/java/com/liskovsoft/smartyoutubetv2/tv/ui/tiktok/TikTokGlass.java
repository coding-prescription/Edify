package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Glass chrome drawn outside provider content. Gradients are rebuilt only for new bounds. */
public final class TikTokGlass extends Drawable {
    static final int PINK = 0xfffe2c55;
    static final int CYAN = 0xff25f4ee;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF shape = new RectF();
    private final float density;
    private final boolean primary;
    private Drawable icon;
    private boolean blue;
    private LinearGradient border;
    private float radius;

    TikTokGlass(Context context, boolean primary) {
        density = context.getResources().getDisplayMetrics().density;
        this.primary = primary;
    }

    void setBlue(boolean value) {
        blue = value;
        invalidateSelf();
    }

    void setIcon(Drawable icon) {
        this.icon = icon;
        if (icon != null) {
            int size = Math.round((primary ? 25 : 19) * density);
            int x = getBounds().centerX() - size / 2;
            int y = getBounds().centerY() - size / 2;
            icon.setBounds(x, y, x + size, y + size);
        }
        invalidateSelf();
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        float size = Math.min(bounds.width(), bounds.height()) - 6 * density;
        float half = Math.max(0, size) / 2;
        shape.set(bounds.exactCenterX() - half, bounds.exactCenterY() - half,
                bounds.exactCenterX() + half, bounds.exactCenterY() + half);
        radius = half;
        border = shape.height() > 0
                ? new LinearGradient(0, shape.top, 0, shape.bottom, PINK, CYAN, Shader.TileMode.CLAMP)
                : null;
        setIcon(icon);
    }

    @Override
    public void draw(Canvas canvas) {
        boolean focused = false;
        boolean selected = false;
        boolean enabled = false;
        for (int state : getState()) {
            focused |= state == android.R.attr.state_focused;
            selected |= state == android.R.attr.state_selected;
            enabled |= state == android.R.attr.state_enabled;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(focused ? 0xf045414e : selected ? 0xe834303e : 0xde201d27);
        canvas.drawRoundRect(shape, radius, radius, paint);

        boolean blueActive = blue && selected;
        paint.setStyle(Paint.Style.STROKE);
        if (focused || selected) {
            paint.setShader(blueActive ? null : border);
            paint.setColor(0xff7aacff);
            paint.setStrokeWidth(3 * density);
            paint.setAlpha(blueActive ? 52 : 22);
            canvas.drawRoundRect(shape, radius, radius, paint);
        }
        paint.setShader(blueActive ? null : border);
        paint.setColor(blueActive ? 0xff8bb5ff : 0xffeef4ff);
        paint.setStrokeWidth(density);
        paint.setAlpha(!enabled ? 68 : focused ? 216 : selected ? 183 : primary ? 155 : 113);
        canvas.drawRoundRect(shape, radius, radius, paint);
        paint.setShader(null);
        if (icon != null) icon.draw(canvas);
    }

    @Override public boolean isStateful() { return true; }
    @Override protected boolean onStateChange(int[] state) { invalidateSelf(); return true; }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
