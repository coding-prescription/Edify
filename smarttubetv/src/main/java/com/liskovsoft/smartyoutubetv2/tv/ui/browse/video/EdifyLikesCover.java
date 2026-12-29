package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Static collection artwork. Geometry and gradients are rebuilt only when its bounds change. */
public final class EdifyLikesCover extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path heart = new Path();
    private final Path clip = new Path();
    private final RectF bounds = new RectF();
    private Shader background;
    private Shader illumination;
    private Shader heartGlow;
    private Shader heartFill;

    public EdifyLikesCover(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        float size = Math.min(width, height);
        if (size <= 0) return;
        float x = (width - size) / 2;
        bounds.set(x + .5f, .5f, x + size - .5f, size - .5f);
        float radius = size * .075f;
        clip.reset();
        clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        background = new LinearGradient(x, 0, x + size, size,
                new int[]{0xff241241, 0xff4f277d, 0xff241744}, null, Shader.TileMode.CLAMP);
        illumination = new RadialGradient(x + size * .27f, size * .28f, size * .78f,
                0xbbe66ebd, 0x00e66ebd, Shader.TileMode.CLAMP);
        heartGlow = new RadialGradient(x + size * .5f, size * .5f, size * .38f,
                0xaafb90eb, 0x00fb90eb, Shader.TileMode.CLAMP);
        heartFill = new LinearGradient(x + size * .28f, size * .27f, x + size * .69f, size * .75f,
                new int[]{0xffffc8ed, 0xfff48ed8, 0xff9853d5},
                new float[]{0f, .42f, 1f}, Shader.TileMode.CLAMP);
        heart.reset();
        heart.moveTo(x + size * .5f, size * .75f);
        heart.cubicTo(x + size * .43f, size * .69f, x + size * .22f, size * .55f, x + size * .22f, size * .41f);
        heart.cubicTo(x + size * .22f, size * .25f, x + size * .41f, size * .23f, x + size * .5f, size * .36f);
        heart.cubicTo(x + size * .59f, size * .23f, x + size * .78f, size * .25f, x + size * .78f, size * .41f);
        heart.cubicTo(x + size * .78f, size * .55f, x + size * .57f, size * .69f, x + size * .5f, size * .75f);
        heart.close();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (background == null) return;
        paint.setStyle(Paint.Style.FILL);
        canvas.save();
        canvas.clipPath(clip);
        paint.setShader(background);
        canvas.drawRect(bounds, paint);
        paint.setShader(illumination);
        canvas.drawRect(bounds, paint);
        paint.setShader(heartGlow);
        canvas.drawRect(bounds, paint);
        paint.setShader(heartFill);
        canvas.drawPath(heart, paint);
        canvas.restore();
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(getResources().getDisplayMetrics().density);
        paint.setColor(0x66ffffff);
        canvas.drawPath(clip, paint);
    }
}
