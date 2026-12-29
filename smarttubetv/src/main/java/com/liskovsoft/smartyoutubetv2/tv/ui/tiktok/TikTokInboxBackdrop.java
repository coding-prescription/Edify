package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.view.Gravity;

/** Static inbox lighting, composited once into a small filtered texture. */
public final class TikTokInboxBackdrop extends BitmapDrawable {
    private static Bitmap ambient;

    public TikTokInboxBackdrop(Resources resources) {
        super(resources, artwork());
        setGravity(Gravity.FILL);
        setFilterBitmap(true);
    }

    private static synchronized Bitmap artwork() {
        if (ambient != null) return ambient;
        ambient = Bitmap.createBitmap(400, 225, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(ambient);
        Paint paint = new Paint(Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0, 0, 340, 225, 0xff090d16, 0xff12152a, Shader.TileMode.CLAMP));
        canvas.drawPaint(paint);
        glow(canvas, paint, 285, 42, 180, 143, 0x3942ddf5);
        glow(canvas, paint, 396, 19, 146, 169, 0x539b70ff);
        glow(canvas, paint, 46, 194, 170, 125, 0x3b7650ed);
        glow(canvas, paint, 30, 61, 117, 100, 0x2342ddf5);
        glow(canvas, paint, 380, 179, 115, 102, 0x20e56ccb);
        return ambient;
    }

    private static void glow(Canvas canvas, Paint paint, int x, int y, int width, int height, int color) {
        int rgb = color & 0xffffff;
        int alpha = color >>> 24;
        RadialGradient light = new RadialGradient(0, 0, 1,
                new int[]{color, rgb | (alpha / 2 << 24), rgb},
                new float[]{0, .53f, 1}, Shader.TileMode.CLAMP);
        Matrix position = new Matrix();
        position.setScale(width, height);
        position.postTranslate(x, y);
        light.setLocalMatrix(position);
        paint.setShader(light);
        canvas.drawPaint(paint);
    }
}
