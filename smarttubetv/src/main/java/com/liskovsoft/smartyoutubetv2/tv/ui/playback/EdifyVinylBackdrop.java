package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;

final class EdifyVinylBackdrop extends ImageView {
    static final int WIDTH = 48;
    static final int HEIGHT = 27;
    static final long DRIFT_MS = 25_000;
    private static final int BLUR_RADIUS = 2;
    private boolean foreground;
    private final ValueAnimator drift = ValueAnimator.ofFloat(0, (float) (2 * Math.PI));

    EdifyVinylBackdrop(Context context) {
        super(context);
        setScaleType(ScaleType.CENTER_CROP);
        setAlpha(.27f);
        move(0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        drift.setDuration(DRIFT_MS);
        drift.setRepeatCount(ValueAnimator.INFINITE);
        drift.setInterpolator(new LinearInterpolator());
        drift.addUpdateListener(animation -> move((float) animation.getAnimatedValue()));
    }

    private void move(float angle) {
        // Minimum 4% overhang on each side exceeds both pan amplitudes.
        float scale = 1.124f - .0375f * (float) Math.cos(angle);
        setScaleX(scale);
        setScaleY(scale);
        setTranslationX(getWidth() * .03125f * (float) Math.sin(angle));
        setTranslationY(getHeight() * .015f * (float) Math.sin(2 * angle));
    }

    void showArtwork(boolean enabled) {
        setVisibility(enabled ? VISIBLE : GONE);
        updateMotion(foreground);
    }

    void updateMotion(boolean foreground) {
        this.foreground = foreground;
        if (foreground && getVisibility() == VISIBLE && getDrawable() != null) {
            if (!drift.isStarted()) drift.start();
        } else if (drift.isStarted()) {
            drift.cancel();
            move(0);
        }
    }

    static Bitmap blur(Bitmap source) {
        Bitmap sample = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        float scale = Math.max((float) WIDTH / source.getWidth(), (float) HEIGHT / source.getHeight());
        float halfWidth = source.getWidth() * scale / 2;
        float halfHeight = source.getHeight() * scale / 2;
        new Canvas(sample).drawBitmap(source, null, new RectF(WIDTH / 2f - halfWidth, HEIGHT / 2f - halfHeight,
                WIDTH / 2f + halfWidth, HEIGHT / 2f + halfHeight), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] pixels = new int[WIDTH * HEIGHT];
        int[] scratch = new int[pixels.length];
        sample.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT);
        for (int pass = 0; pass < 2; pass++) {
            blurPass(pixels, scratch, true);
            blurPass(scratch, pixels, false);
        }
        sample.setPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT);
        return sample;
    }

    private static void blurPass(int[] source, int[] result, boolean horizontal) {
        int samples = BLUR_RADIUS * 2 + 1;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int red = 0, green = 0, blue = 0;
                for (int offset = -BLUR_RADIUS; offset <= BLUR_RADIUS; offset++) {
                    int sx = horizontal ? Math.max(0, Math.min(WIDTH - 1, x + offset)) : x;
                    int sy = horizontal ? y : Math.max(0, Math.min(HEIGHT - 1, y + offset));
                    int color = source[sy * WIDTH + sx];
                    red += color >> 16 & 255;
                    green += color >> 8 & 255;
                    blue += color & 255;
                }
                result[y * WIDTH + x] = 0xff000000 | (red / samples << 16) | (green / samples << 8) | blue / samples;
            }
        }
    }
}
