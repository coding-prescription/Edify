package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import androidx.leanback.widget.HorizontalGridView;

/** Concave panorama anchored to the untransformed viewport, independent of focus. */
final class RecentSearchPanorama {
    private final HorizontalGridView grid;
    private final float camera;
    private final RecyclerView.OnScrollListener scroll = new RecyclerView.OnScrollListener() {
        @Override public void onScrolled(RecyclerView view, int dx, int dy) { apply(); }
    };
    private final View.OnLayoutChangeListener layout = (v, l, t, r, b, ol, ot, or, ob) -> apply();

    RecentSearchPanorama(HorizontalGridView grid) {
        this.grid = grid;
        camera = 1800 * grid.getResources().getDisplayMetrics().density;
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        grid.setPadding(0, Math.round(12 * grid.getResources().getDisplayMetrics().density), 0,
                Math.round(12 * grid.getResources().getDisplayMetrics().density));
        grid.addOnScrollListener(scroll);
        grid.addOnLayoutChangeListener(layout);
    }

    static float position(float center, float viewport) {
        return viewport <= 0 ? 0 : Math.max(-1, Math.min(1, (center - viewport / 2) / (viewport / 2)));
    }
    static float rotation(float position) { return -position * 5; }
    static float scale(float position) { return 1f; }

    void apply() {
        for (int i = 0; i < grid.getChildCount(); i++) {
            View card = grid.getChildAt(i);
            float x = position((card.getLeft() + card.getRight()) / 2f, grid.getWidth());
            // setCameraDistance invalidates even when unchanged.
            if (Math.abs(card.getCameraDistance() - camera) > .5f) card.setCameraDistance(camera);
            if (card.getRotationY() != rotation(x)) card.setRotationY(rotation(x));
        }
    }

    static void focusChanged(View card, boolean focused) {
        View content = ((android.view.ViewGroup) card).getChildAt(0);
        float target = focused ? 1.055f : 1;
        content.animate().scaleX(target).scaleY(target).setDuration(220).start();
    }

    static void reset(View card) {
        card.animate().cancel();
        card.setScaleX(1); card.setScaleY(1); card.setRotationY(0);
        card.setTranslationX(0); card.setTranslationY(0); card.setTranslationZ(0);
        View child = ((android.view.ViewGroup) card).getChildAt(0);
        child.animate().cancel(); child.setScaleX(1); child.setScaleY(1);
    }

    void close() {
        grid.removeOnScrollListener(scroll);
        grid.removeOnLayoutChangeListener(layout);
        grid.animate().cancel(); grid.setScaleX(1); grid.setScaleY(1);
        for (int i = 0; i < grid.getChildCount(); i++) reset(grid.getChildAt(i));
    }
}
