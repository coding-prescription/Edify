package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;

final class LyricsView extends View {
    private final TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private final ValueAnimator motion = ValueAnimator.ofFloat(1, 0);
    private Lyrics lyrics = Lyrics.LOADING;
    private StaticLayout[] rows = new StaticLayout[1];
    private int active = -1;
    private float shift;

    LyricsView(Context context) {
        super(context);
        setFocusable(false);
        setClickable(false);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        motion.setDuration(280);
        motion.addUpdateListener(a -> {
            shift = (float) a.getAnimatedValue();
            invalidate();
        });
    }

    void sample(long position) {
        if (lyrics.message == null) display(lyrics, position, false);
    }

    void display(Lyrics value, long position, boolean seek) {
        boolean changed = value != lyrics;
        int next = value.at(position);
        if (!seek && !changed && next == active) return;
        motion.cancel();
        int previous = active;
        active = next;
        if (changed) {
            lyrics = value;
            rows = new StaticLayout[Math.max(1, value.lines.size())];
        }
        if (!changed && !seek && previous >= 0 && next == previous + 1 && getWidth() > 0) {
            motion.setFloatValues(shift + distance(previous, next), 0);
            motion.start();
        } else shift = 0;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float sp = getResources().getDisplayMetrics().scaledDensity;
        float size = Math.max(18 * sp, Math.min(23 * sp, w / 21f));
        if (w != oldW || size != paint.getTextSize()) {
            paint.setTextSize(size);
            java.util.Arrays.fill(rows, null);
        }
    }

    private StaticLayout row(int index) {
        if (rows[index] == null) {
            String line = lyrics.message != null ? lyrics.message : lyrics.lines.get(index);
            rows[index] = new StaticLayout(line, paint, Math.max(1, getWidth() * 9 / 10),
                    Layout.Alignment.ALIGN_CENTER, 1.08f, 0, false);
        }
        return rows[index];
    }

    private float distance(int a, int b) {
        return (row(a).getHeight() + row(b).getHeight()) / 2f + paint.getTextSize() * .78f;
    }

    @Override protected void onDraw(Canvas canvas) {
        float center = getHeight() / 2f;
        int first = Math.max(0, active);
        float y = center + shift;
        drawRow(canvas, first, y);
        float above = y;
        for (int i = first - 1; i >= 0 && above > 0; i--) {
            above -= distance(i, i + 1);
            drawRow(canvas, i, above);
        }
        for (int i = first + 1; i < rows.length && y < getHeight(); i++) {
            y += distance(i, i - 1);
            drawRow(canvas, i, y);
        }
    }

    private void drawRow(Canvas canvas, int index, float y) {
        StaticLayout layout = row(index);
        boolean bright = lyrics.message != null || index == active;
        paint.setFakeBoldText(bright);
        paint.setColor(bright ? 0xffffffff : 0xffb8bfce);
        float edge = Math.min(y, getHeight() - y);
        paint.setAlpha((int) (255 * Math.max(.12f, Math.min(1, edge / Math.max(1, getHeight() * .22f)))));
        canvas.save();
        canvas.translate((getWidth() - layout.getWidth()) / 2f, y - layout.getHeight() / 2f);
        layout.draw(canvas);
        canvas.restore();
        paint.setFakeBoldText(false);
    }

    @Override protected void onDetachedFromWindow() {
        motion.cancel();
        shift = 0;
        super.onDetachedFromWindow();
    }
}
