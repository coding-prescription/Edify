package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.Arrays;
import java.util.Random;

/** Soft translucent spheres, using three cached 24px sprites under the platter. */
final class VinylDust extends View {
    private static final int COUNT = 624;
    private final Field field = new Field();
    private final float[] x = new float[COUNT], y = new float[COUNT], brightness = new float[COUNT];
    private Bitmap[] sprites;
    private final RectF target = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final Runnable tick = this::advance;
    private float radius;
    private int[] colors;
    private long previous;
    private boolean visible;
    private boolean emitting;
    private boolean scheduled;

    VinylDust(Context context) {
        super(context);
        dp = getResources().getDisplayMetrics().density;
        paint.setStrokeCap(Paint.Cap.ROUND);
        Random random = new Random(741);
        for (int i = 0; i < COUNT; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            x[i] = (float) Math.cos(angle);
            y[i] = (float) Math.sin(angle);
            brightness[i] = .52f + .47f * random.nextFloat();
        }
    }

    void setDiameter(int diameter) {
        radius = diameter * .5f;
        invalidate();
    }

    void setPalette(int[] colors) {
        this.colors = colors;
        if (colors != null) {
            sprites = new Bitmap[3];
            Paint soft = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 3; i++) {
                int rgb = colors[i] & 0xffffff;
                sprites[i] = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
                soft.setShader(new RadialGradient(12, 12, 12,
                        new int[]{0x88000000 | rgb, 0x40000000 | rgb, rgb},
                        new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
                new Canvas(sprites[i]).drawCircle(12, 12, 12, soft);
            }
            paint.setFilterBitmap(true);
        } else sprites = null;
        syncMotion();
        invalidate();
    }

    void setMotion(boolean visible, boolean emitting) {
        this.visible = visible;
        this.emitting = emitting;
        syncMotion();
    }

    private boolean canRender() {
        return visible && colors != null && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE;
    }

    private void syncMotion() {
        if (!canRender()) {
            stop();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (scheduled && field.emitting != emitting) step(now);
        field.retarget(emitting);
        if (!scheduled && field.hasWork()) {
            previous = now;
            schedule();
        }
    }

    private void schedule() {
        scheduled = true;
        postOnAnimationDelayed(tick, 45);
    }

    private void step(long now) {
        field.advance(now - previous);
        previous = now;
        invalidate();
    }

    private void advance() {
        scheduled = false;
        if (!canRender()) {
            stop();
            return;
        }
        step(SystemClock.uptimeMillis());
        if (field.hasWork()) schedule();
    }

    private void stop() {
        if (scheduled) removeCallbacks(tick);
        scheduled = false;
        if (!field.hasWork()) return;
        field.reset();
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncMotion();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (field != null) syncMotion();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (field != null) syncMotion();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!canRender() || field.active == 0 || radius <= 0) return;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float reach = Math.min(radius * .4f, 52 * dp);
        for (int i = 0; i < COUNT; i++) {
            float t = field.progress(i);
            if (t >= 1) continue;
            float r = radius - dp + reach * t * t;
            float px = cx + x[i] * r, py = cy + y[i] * r;
            float edge = Math.min(Math.min(px, getWidth() - px), Math.min(py, getHeight() - py));
            float light = Math.min(1, edge / (7 * dp)) * (1 - t * t) * brightness[i];
            // Newly born grains softly appear near the rim.
            light *= Math.min(1, t * Field.LIFETIME_MS / 160);
            if (light <= 0) continue;
            float size = dp * (1.35f + brightness[i] * .7f);
            target.set(px - size, py - size, px + size, py + size);
            paint.setAlpha(Math.round(190 * light));
            canvas.drawBitmap(sprites[i % 3], null, target, paint);
        }
    }

    static final class Field {
        static final int RAMP_MS = 280;
        static final int LIFETIME_MS = 5200;
        private static final double RATE = (COUNT - 2) / (double) LIFETIME_MS;

        private final double[] births = new double[COUNT];
        private final Random random = new Random(93);
        private double clock;
        private double rampTime;
        private double start;
        private double credit;
        private double threshold = 1;
        private int first;
        private int active;
        private boolean emitting;

        void retarget(boolean emit) {
            if (emitting == emit) return;
            start = level();
            rampTime = 0;
            emitting = emit;
        }

        double level() {
            double t = rampTime / RAMP_MS;
            return start + ((emitting ? 1 : 0) - start) * t * t * (3 - 2 * t);
        }

        boolean hasWork() {
            return emitting || level() > 0 || active > 0;
        }

        int activeCount() {
            return active;
        }

        float progress(int slot) {
            return (float) Math.min(1, (clock - births[slot]) / LIFETIME_MS);
        }

        void advance(long elapsed) {
            // Match the existing capped motion step after a delayed frame.
            double dt = Math.min(120, Math.max(0, elapsed));
            clock += dt;
            while (active > 0 && clock - births[first] >= LIFETIME_MS) {
                first = (first + 1) % COUNT;
                active--;
            }
            double oldLevel = level();
            rampTime = Math.min(RAMP_MS, rampTime + dt);
            double produced = (oldLevel + level()) * .5 * dt * RATE;
            credit += produced;
            while (credit >= threshold) {
                credit -= threshold;
                if (active < COUNT) {
                    // Interleave births within this frame, preserving chronological slot order.
                    births[(first + active) % COUNT] = clock - dt * credit / produced;
                    active++;
                }
                threshold = .65 + random.nextDouble() * .7;
            }
        }

        void reset() {
            Arrays.fill(births, -LIFETIME_MS);
            clock = 0;
            start = 0;
            rampTime = 0;
            emitting = false;
            credit = 0;
            first = 0;
            active = 0;
            threshold = 1;
        }

        Field() {
            reset();
        }
    }

    // Called only by the artwork worker. Prefer populated, colorful, widely spaced bins.
    static int[] palette(int[] pixels) {
        int[] count = new int[64], red = new int[64], green = new int[64], blue = new int[64];
        for (int pixel : pixels) {
            if (Color.alpha(pixel) < 128) continue;
            int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
            int bin = (r >> 6) * 16 + (g >> 6) * 4 + (b >> 6);
            count[bin]++;
            red[bin] += r;
            green[bin] += g;
            blue[bin] += b;
        }
        int[] result = new int[3];
        float[] hsv = new float[3];
        for (int n = 0; n < result.length; n++) {
            double best = -1;
            int pick = -1;
            for (int i = 0; i < count.length; i++) {
                if (count[i] == 0) continue;
                int r = red[i] / count[i], g = green[i] / count[i], b = blue[i] / count[i];
                Color.RGBToHSV(r, g, b, hsv);
                double score = Math.sqrt(count[i]) * (.15 + hsv[1]) * (.1 + hsv[2]);
                for (int j = 0; j < n; j++) {
                    int c = result[j];
                    int distance = Math.abs(Color.red(c) - r) + Math.abs(Color.green(c) - g)
                            + Math.abs(Color.blue(c) - b);
                    score *= Math.min(1, distance / 240.0);
                }
                if (score > best) {
                    best = score;
                    pick = i;
                }
            }
            if (pick < 0) {
                if (n == 0) return null;
                // Flat artwork has fewer than three swatches. Keep its hue, vary luminance.
                Color.colorToHSV(result[0], hsv);
                hsv[2] = n == 1 ? .58f : .96f;
            } else {
                Color.RGBToHSV(red[pick] / count[pick], green[pick] / count[pick], blue[pick] / count[pick], hsv);
                hsv[1] = Math.min(.8f, hsv[1]);
                hsv[2] = .68f + .22f * hsv[2];
                count[pick] = 0;
            }
            result[n] = Color.HSVToColor(hsv);
        }
        return result;
    }
}
