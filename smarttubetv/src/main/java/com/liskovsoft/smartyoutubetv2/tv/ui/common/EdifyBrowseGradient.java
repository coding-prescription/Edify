package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** A small shared static ambient surface. Browse and Search each draw it in one pass. */
public final class EdifyBrowseGradient extends BitmapDrawable {
    private static Bitmap ambient;

    public EdifyBrowseGradient(Context context) {
        super(context.getResources(), ambientBitmap(context));
        setGravity(android.view.Gravity.FILL);
        setFilterBitmap(true);
    }

    private static synchronized Bitmap ambientBitmap(Context context) {
        if (ambient != null) return ambient;
        int[] palette = context.getResources().getIntArray(R.array.edify_browse_gradient_colors);
        ambient = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(ambient);
        Paint paint = new Paint(Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0, 0, 0, 180, palette[1], palette[0], Shader.TileMode.CLAMP));
        canvas.drawPaint(paint);
        glow(canvas, paint, 52, -7, 155, 101, palette[2]);
        glow(canvas, paint, 268, 13, 140, 100, palette[3]);
        glow(canvas, paint, 161, -10, 109, 87, palette[4]);
        return ambient;
    }

    private static void glow(Canvas canvas, Paint paint, int x, int y, int width, int height, int color) {
        int rgb = color & 0x00ffffff;
        int alpha = color >>> 24;
        RadialGradient gradient = new RadialGradient(0, 0, 1,
                new int[]{color, rgb | (alpha * 3 / 4 << 24), rgb | (alpha / 5 << 24), rgb},
                new float[]{0f, .36f, .72f, 1f}, Shader.TileMode.CLAMP);
        android.graphics.Matrix transform = new android.graphics.Matrix();
        transform.setScale(width, height);
        transform.postTranslate(x, y);
        gradient.setLocalMatrix(transform);
        paint.setShader(gradient);
        canvas.drawPaint(paint);
    }
}
