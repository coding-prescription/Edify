package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import com.liskovsoft.smartyoutubetv2.tv.ui.search.tags.SearchTerminalBackdrop;
import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokInboxBackdrop;
import java.util.Random;

/** Owned by committed destinations, never by navigation focus. All textures are small and lazy. */
final class EdifySectionAtmosphere extends View {
    static final int NORMAL = 0, SEARCH = 1, TIKTOK = 2;
    static final int TRANSITION_MS = 420;
    private int destination;
    private float searchAlpha, tikTokAlpha;
    private Drawable search, tikTok;
    private ValueAnimator transition;
    private boolean resumed;
    private boolean scheduled;
    private long previous;
    private float[] x, y, depth;
    private final Paint dust = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable tick = this::advance;

    EdifySectionAtmosphere(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void select(int section) {
        if (destination == section) return;
        destination = section;
        if (transition != null) transition.cancel();
        if (section == SEARCH && search == null) {
            search = new SearchTerminalBackdrop(getResources());
            if (x == null) {
                x = new float[56]; y = new float[56]; depth = new float[56];
                Random r = new Random(7106);
                for (int i = 0; i < x.length; i++) {
                    x[i] = r.nextFloat(); y[i] = r.nextFloat(); depth[i] = .35f + .65f * r.nextFloat();
                }
                dust.setShader(new RadialGradient(0, 0, 1,
                        new int[]{0xfaffffff, 0xaaffffff, 0x00dceaff},
                        new float[]{0, .35f, 1}, Shader.TileMode.CLAMP));
            }
        }
        if (section == TIKTOK && tikTok == null) tikTok = new TikTokInboxBackdrop(getResources());
        float fromSearch = searchAlpha, fromTikTok = tikTokAlpha;
        transition = ValueAnimator.ofFloat(0, 1);
        transition.setDuration(TRANSITION_MS);
        transition.setInterpolator(new AccelerateDecelerateInterpolator());
        transition.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            searchAlpha = fromSearch + ((section == SEARCH ? 1 : 0) - fromSearch) * t;
            tikTokAlpha = fromTikTok + ((section == TIKTOK ? 1 : 0) - fromTikTok) * t;
            if (t == 1 && section != SEARCH) search = null;
            if (t == 1 && section != TIKTOK) tikTok = null;
            invalidate();
        });
        transition.start();
        sync();
    }

    void setResumed(boolean value) {
        resumed = value;
        if (!value && transition != null) transition.end();
        sync();
    }

    private boolean moving() {
        return resumed && destination == SEARCH && isAttachedToWindow() && isShown()
                && getWindowVisibility() == VISIBLE;
    }

    private void sync() {
        if (!moving()) {
            removeCallbacks(tick);
            scheduled = false;
        } else if (!scheduled) {
            previous = SystemClock.uptimeMillis();
            scheduled = true;
            postOnAnimationDelayed(tick, 45);
        }
    }

    private void advance() {
        scheduled = false;
        if (!moving()) return;
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(100, now - previous) / 1000f;
        for (int i = 0; i < x.length; i++) {
            x[i] = driftX(x[i], y[i], i, dt);
            y[i] = driftY(y[i], depth[i], dt);
        }
        invalidate();
        sync();
    }

    @Override protected void onDraw(Canvas c) {
        // Normalize the lower overlay so its final contribution remains tikTokAlpha.
        // This gives a true three-way blend without a full-screen offscreen layer.
        layer(c, tikTok, Math.min(1, tikTokAlpha / Math.max(.0001f, 1 - searchAlpha)));
        layer(c, search, searchAlpha);
        if (!moving() || x == null) return;
        float dp = getResources().getDisplayMetrics().density;
        for (int i = 0; i < x.length; i++) {
            float light = illumination(x[i], y[i]);
            dust.setAlpha((int) (205 * light * (.55f + .45f * depth[i]) * searchAlpha));
            float radius = dp * (.68f + .67f * depth[i]);
            c.save();
            c.translate(x[i] * getWidth(), y[i] * getHeight());
            c.scale(radius, radius);
            c.drawCircle(0, 0, 1, dust);
            c.restore();
        }
    }

    static float driftX(float x, float y, int slot, float seconds) {
        return (x + 1 + seconds * .005f * (float) Math.sin(6.28f * y + slot)) % 1;
    }

    static float driftY(float y, float depth, float seconds) {
        return (y + seconds * (.006f + .009f * depth)) % 1;
    }

    static float illumination(float x, float y) {
        float dx = (x - .5f) / .55f, dy = (y - .57f) / .66f;
        return Math.max(0, 1 - dx * dx - dy * dy) * Math.min(1, Math.min(y, 1 - y) * 14);
    }

    private void layer(Canvas c, Drawable d, float alpha) {
        if (d == null || alpha <= 0) return;
        d.setBounds(0, 0, getWidth(), getHeight());
        d.setAlpha(Math.round(alpha * 255));
        d.draw(c);
    }

    void close() {
        resumed = false;
        if (transition != null) transition.cancel();
        sync();
        search = tikTok = null;
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); sync(); }
    @Override protected void onDetachedFromWindow() { close(); super.onDetachedFromWindow(); }
    @Override protected void onVisibilityChanged(View v, int visibility) { super.onVisibilityChanged(v, visibility); sync(); }
    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); sync(); }
}
