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
import android.graphics.drawable.StateListDrawable;

/** Focus lighting stays inside the view's transparent gutter on all four edges. */
final class TikTokInboxHighlight extends Drawable {
    static final int GUTTER_DP = 8;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area = new RectF();
    private final float density;
    private final float radiusDp;
    private final boolean focused;
    private final boolean setup;
    private LinearGradient edge;
    private LinearGradient surface;
    private int alpha = 255;

    static Drawable background(Context context, int trigger, boolean setup) {
        StateListDrawable states = new StateListDrawable();
        states.setEnterFadeDuration(130);
        states.setExitFadeDuration(130);
        states.addState(new int[]{trigger}, new TikTokInboxHighlight(context, true, setup));
        states.addState(new int[0], new TikTokInboxHighlight(context, false, setup));
        return states;
    }

    private TikTokInboxHighlight(Context context, boolean focused, boolean setup) {
        this.focused = focused;
        this.setup = setup;
        density = context.getResources().getDisplayMetrics().density;
        radiusDp = setup ? 21 : 11;
    }

    @Override protected void onBoundsChange(Rect bounds) {
        area.set(bounds);
        area.inset(GUTTER_DP * density, GUTTER_DP * density);
        if (area.isEmpty()) return;
        edge = new LinearGradient(area.left, 0, area.right, 0,
                new int[]{0xff71e9f9, 0xffacbffc, 0xffc69aff},
                new float[]{0, .54f, 1}, Shader.TileMode.CLAMP);
        surface = new LinearGradient(area.left, area.top, area.right, area.bottom,
                focused ? 0xff334e60 : 0xff273246,
                focused ? 0xff494363 : 0xff28283e, Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas canvas) {
        if (area.isEmpty()) return;
        float radius = radiusDp * density;
        if (focused) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setShader(edge);
            for (int ring = 7; ring >= 1; ring--) {
                paint.setStrokeWidth(ring * 2 * density);
                paint.setAlpha(alpha * (16 - 2 * ring) / 255);
                canvas.drawRoundRect(area, radius, radius, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(surface);
        paint.setAlpha(alpha * (focused ? 213 : 168) / 255);
        canvas.drawRoundRect(area, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setShader(focused || setup ? edge : null);
        paint.setColor(0xffb9c7e5);
        paint.setAlpha(alpha * (focused ? 232 : setup ? 121 : 55) / 255);
        canvas.drawRoundRect(area, radius, radius, paint);
    }

    @Override public void setAlpha(int value) { alpha = value; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
