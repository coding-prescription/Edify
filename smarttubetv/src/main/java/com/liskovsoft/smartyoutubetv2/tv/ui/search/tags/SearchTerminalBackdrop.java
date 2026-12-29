package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.view.Gravity;

/** Static navy and indigo bloom, rasterized on first section entry. */
public final class SearchTerminalBackdrop extends BitmapDrawable {
    public SearchTerminalBackdrop(Resources resources) {
        super(resources, render());
        setGravity(Gravity.FILL);
        setFilterBitmap(true);
    }

    private static Bitmap render() {
        Bitmap bitmap = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, 0, 480, 270, 0xff080b12, 0xff151827, Shader.TileMode.CLAMP));
        c.drawPaint(p);
        glow(c, p, 238, 148, 286, 178, 0xff28304f);
        glow(c, p, 229, 166, 194, 113, 0x7046587c);
        p.setShader(new LinearGradient(0, 165, 0, 270, 0x0005070c, 0xf205070c, Shader.TileMode.CLAMP));
        c.drawPaint(p);
        return bitmap;
    }

    private static void glow(Canvas c, Paint p, float x, float y, float w, float h, int color) {
        RadialGradient shader = new RadialGradient(0, 0, 1,
                new int[]{color, color & 0xffffff}, null, Shader.TileMode.CLAMP);
        Matrix matrix = new Matrix();
        matrix.setScale(w, h);
        matrix.postTranslate(x, y);
        shader.setLocalMatrix(matrix);
        p.setShader(shader);
        c.drawPaint(p);
    }
}
