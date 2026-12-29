package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Drawn as a SeekBar layer. Android owns the progress level and thumb position. */
final class TikTokProgressFill extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix scale = new Matrix();
    private final RectF track = new RectF();
    private final LinearGradient gradient = new LinearGradient(0, 0, 1, 0,
            TikTokGlass.PINK, TikTokGlass.CYAN, Shader.TileMode.CLAMP);
    private final float density;
    private final boolean fill;

    TikTokProgressFill(Context context, boolean fill) {
        density = context.getResources().getDisplayMetrics().density;
        this.fill = fill;
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float width = fill ? bounds.width() * getLevel() / 10000f : bounds.width();
        if (width <= 0) return;
        // ProgressBar mirrors its canvas when the track is configured for RTL.
        float left = bounds.left;
        float center = bounds.exactCenterY();
        if (fill) {
            scale.setScale(width, 1);
            scale.postTranslate(left, 0);
            gradient.setLocalMatrix(scale);
            paint.setShader(gradient);
            paint.setAlpha(45);
            track.set(left, center - 3 * density, left + width, center + 3 * density);
            canvas.drawRoundRect(track, density, density, paint);
            paint.setAlpha(231);
        } else {
            paint.setColor(0x66b2b5c0);
        }
        track.set(left, center - 1.5f * density, left + width, center + 1.5f * density);
        canvas.drawRoundRect(track, density, density, paint);
    }

    @Override protected boolean onLevelChange(int level) { invalidateSelf(); return fill; }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
