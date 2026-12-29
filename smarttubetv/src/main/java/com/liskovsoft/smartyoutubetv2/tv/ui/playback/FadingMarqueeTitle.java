package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.content.Context;
import android.graphics.*;
import android.widget.TextView;

/** A text-viewport-only alpha mask; no opaque overlays over animated artwork. */
final class FadingMarqueeTitle extends TextView {
    private final Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int maskWidth;

    FadingMarqueeTitle(Context context) {
        super(context);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    boolean needsMask() {
        return getLayout() != null && getLayout().getLineCount() > 0
                && getLayout().getLineWidth(0) > getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!needsMask()) { super.onDraw(canvas); return; }
        int width = getWidth();
        if (maskWidth != width) {
            maskWidth = width;
            float edge = Math.min(.15f, 18 * getResources().getDisplayMetrics().density / width);
            mask.setShader(new LinearGradient(0, 0, width, 0,
                    new int[]{0x00ffffff, 0xffffffff, 0xffffffff, 0x00ffffff},
                    new float[]{0, edge, 1 - edge, 1}, Shader.TileMode.CLAMP));
        }
        int saved = canvas.saveLayer(0, 0, width, getHeight(), null);
        super.onDraw(canvas);
        canvas.drawRect(0, 0, width, getHeight(), mask);
        canvas.restoreToCount(saved);
    }
}
