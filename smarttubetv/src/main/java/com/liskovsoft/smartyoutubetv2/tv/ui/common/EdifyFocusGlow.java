package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** A rounded shadow drawn with cached shaders and an independently inset, sharp stroke. */
public final class EdifyFocusGlow {
    public static final int SPREAD_DP = 7;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF outline = new RectF();
    private final Shader edge;
    private final Shader corner;
    private final float density;
    private final float radius;
    private final float spread;
    private final int champagne;
    private final int highlight;

    public EdifyFocusGlow(Context context, int radiusDp) {
        density = context.getResources().getDisplayMetrics().density;
        radius = radiusDp * density;
        spread = SPREAD_DP * density;
        champagne = ContextCompat.getColor(context, R.color.edify_glass_focus);
        highlight = ContextCompat.getColor(context, R.color.edify_glass_focus_inner);
        float outer = radius + spread;
        int rgb = champagne & 0x00ffffff;
        int[] colors = {rgb | 0x62000000, rgb | 0x36000000, rgb | 0x10000000, rgb};
        edge = new LinearGradient(0, 0, 0, -spread, colors,
                new float[]{0f, .30f, .65f, 1f}, Shader.TileMode.CLAMP);
        corner = new RadialGradient(0, 0, outer, colors,
                new float[]{radius / outer, (radius + .30f * spread) / outer,
                        (radius + .65f * spread) / outer, 1f}, Shader.TileMode.CLAMP);
    }

    public void draw(Canvas canvas, float left, float top, float right, float bottom) {
        draw(canvas, left, top, right, bottom, 1f, true);
    }

    public void draw(Canvas canvas, float left, float top, float right, float bottom,
                     float opacity, boolean focused) {
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(Math.round(255 * opacity));
        if (opacity > 0) drawShadow(canvas, left, top, right, bottom);
        paint.setShader(null);
        if (!focused) return;
        paint.setStyle(Paint.Style.STROKE);
        stroke(canvas, left, top, right, bottom, density, 2 * density, champagne);
        stroke(canvas, left, top, right, bottom, 2.3f * density, .6f * density, highlight);
    }

    private void drawShadow(Canvas canvas, float left, float top, float right, float bottom) {
        drawSide(canvas, left + radius, top, right - left - 2 * radius, 0);
        drawSide(canvas, right, top + radius, bottom - top - 2 * radius, 90);
        drawSide(canvas, right - radius, bottom, right - left - 2 * radius, 180);
        drawSide(canvas, left, bottom - radius, bottom - top - 2 * radius, 270);
        drawCorner(canvas, left + radius, top + radius, 0);
        drawCorner(canvas, right - radius, top + radius, 90);
        drawCorner(canvas, right - radius, bottom - radius, 180);
        drawCorner(canvas, left + radius, bottom - radius, 270);
    }

    private void drawSide(Canvas canvas, float x, float y, float length, int rotation) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(rotation);
        paint.setShader(edge);
        canvas.drawRect(0, -spread, length, 0, paint);
        canvas.restore();
    }

    private void drawCorner(Canvas canvas, float x, float y, int rotation) {
        float outer = radius + spread;
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(rotation);
        canvas.clipRect(-outer, -outer, 0, 0);
        paint.setShader(corner);
        // Draw only the outer annulus, so the glow never paints over the artwork.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(spread);
        canvas.drawCircle(0, 0, radius + spread / 2, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    private void stroke(Canvas canvas, float left, float top, float right, float bottom,
                        float inset, float width, int color) {
        outline.set(left + inset, top + inset, right - inset, bottom - inset);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        canvas.drawRoundRect(outline, radius - inset, radius - inset, paint);
    }
}
