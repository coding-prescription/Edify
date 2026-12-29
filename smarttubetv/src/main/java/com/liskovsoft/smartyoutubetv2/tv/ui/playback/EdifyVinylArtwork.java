package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.LruCache;

import com.liskovsoft.smartyoutubetv2.tv.ui.browse.EdifyArtworkColor;

final class EdifyVinylArtwork {
    static final int LABEL_SIZE = 192;
    private static final int RECORD_SIZE = 480;
    static final LruCache<String, EdifyVinylArtwork> CACHE = new LruCache<>(4);
    final Bitmap record;
    final Bitmap backdrop;
    final int primary;
    final int secondary;
    final int[] dust;

    EdifyVinylArtwork(Bitmap label) {
        int[] pixels = label == null ? null : samplePixels(label);
        dust = pixels == null ? null : VinylDust.palette(pixels);
        int[] colors = pixels == null ? new int[]{0xff36445b, 0xff333045} : EdifyArtworkColor.samplePair(pixels);
        backdrop = label == null ? null : EdifyVinylBackdrop.blur(label);
        primary = colors[0];
        secondary = colors[1];
        record = Bitmap.createBitmap(RECORD_SIZE, RECORD_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(record);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float center = RECORD_SIZE / 2f;
        canvas.drawBitmap(Surface.BASE, 0, 0, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff343943);
        canvas.drawCircle(center, center, 78, paint);
        if (label != null) {
            BitmapShader shader = new BitmapShader(label, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix matrix = new Matrix();
            float scale = 152f / Math.min(label.getWidth(), label.getHeight());
            matrix.setScale(scale, scale);
            matrix.postTranslate(center - label.getWidth() * scale / 2, center - label.getHeight() * scale / 2);
            shader.setLocalMatrix(matrix);
            paint.setShader(shader);
        }
        canvas.drawCircle(center, center, 76, paint);
        paint.setShader(null);
        paint.setColor(0xff07080a);
        canvas.drawCircle(center, center, 4.5f, paint);
    }

    static Bitmap reflections() {
        return Surface.LIGHT;
    }

    static Bitmap grooveTexture() {
        return Surface.BASE;
    }

    private static final class Surface {
        static final Bitmap BASE = grooves();
        static final Bitmap LIGHT = light();

        private static Bitmap grooves() {
            Bitmap bitmap = Bitmap.createBitmap(RECORD_SIZE, RECORD_SIZE, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            float center = RECORD_SIZE / 2f;
            float rim = center - 2;
            paint.setColor(0xff0c0c0e);
            canvas.drawCircle(center, center, rim, paint);
            paint.setColor(0xff19191c);
            canvas.drawCircle(center, center, rim - 7, paint);
            paint.setStyle(Paint.Style.STROKE);
            java.util.Random variation = new java.util.Random(57);
            for (float radius = 80; radius < rim - 8; radius += 1.35f + variation.nextFloat() * .55f) {
                paint.setStrokeWidth(.5f + variation.nextFloat() * .27f);
                paint.setColor((9 + variation.nextInt(18)) << 24 | 0x00b1adb6);
                canvas.drawCircle(center, center, radius - .27f, paint);
                paint.setColor((28 + variation.nextInt(36)) << 24);
                canvas.drawCircle(center, center, radius + .25f, paint);
            }
            float[] divisions = {117, 159, 198};
            for (float radius : divisions) {
                paint.setStrokeWidth(1.9f + variation.nextFloat() * 1.5f);
                paint.setColor(0xff0f0f12);
                canvas.drawCircle(center, center, radius, paint);
                paint.setStrokeWidth(.7f);
                paint.setColor(0xff2a292d);
                canvas.drawCircle(center, center, radius - 1.5f, paint);
            }
            paint.setStrokeWidth(.9f);
            paint.setColor(0xff303034);
            canvas.drawCircle(center, center, rim - 1.4f, paint);
            return bitmap;
        }

        private static Bitmap light() {
            int size = 256;
            int[] pixels = new int[size * size];
            float center = (size - 1) / 2f;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    double dx = x - center;
                    double dy = y - center;
                    double radius = Math.hypot(dx, dy);
                    double fade = Math.max(0, Math.min(1, Math.min((radius - 42) / 15, (123 - radius) / 12)));
                    if (fade == 0) continue;
                    // Gaussian falloff perpendicular to each diagonal has a smooth, flat peak.
                    double first = (dx - dy) / 24;
                    double second = (dx + dy) / 24;
                    double sheen = 36 * Math.exp(-first * first) + 46 * Math.exp(-second * second);
                    int alpha = (int) Math.round(sheen * fade * fade * (3 - 2 * fade));
                    pixels[y * size + x] = alpha << 24 | 0x00a6a4aa;
                }
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
        }
    }

    private static int[] samplePixels(Bitmap label) {
        Bitmap sample = Bitmap.createScaledBitmap(label, 32, 32, true);
        int[] pixels = new int[32 * 32];
        sample.getPixels(pixels, 0, 32, 0, 0, 32, 32);
        if (sample != label) sample.recycle();
        return pixels;
    }
}
