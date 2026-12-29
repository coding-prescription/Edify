package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.leanback.widget.SearchOrbView;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** Equal side reservations keep the navigation on the physical centerline. */
final class EdifyHeaderBand extends FrameLayout {
    private final View strip;
    private final View playing;
    private final View settings;
    private final View profile;
    private final float orbZoom;

    EdifyHeaderBand(Context context, View strip, View playing, View settings, View profile) {
        super(context);
        this.strip = strip;
        this.playing = playing;
        this.settings = settings;
        this.profile = profile;
        styleOrb(settings);
        styleOrb(profile);
        orbZoom = getResources().getFraction(R.fraction.lb_search_orb_focused_zoom, 1, 1);
        addView(strip, new LayoutParams(-1, dp(46), Gravity.CENTER));
        addView(playing, new LayoutParams(dp(168), dp(52), Gravity.LEFT | Gravity.CENTER_VERTICAL));
        addView(settings, new LayoutParams(dp(52), dp(52), Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        addView(profile, new LayoutParams(dp(52), dp(52), Gravity.RIGHT | Gravity.CENTER_VERTICAL));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int side = sideSpace(width, dp(180));
        int inset = Math.min(dp(12), side / 4);
        int sideWidth = Math.max(0, side - inset * 2);
        LayoutParams nav = (LayoutParams) strip.getLayoutParams();
        nav.width = Math.max(0, width - side * 2);
        LayoutParams left = (LayoutParams) playing.getLayoutParams();
        left.width = sideWidth;
        left.leftMargin = inset;

        // Leanback scales the entire orb. Reserve its expanded bounds and a stable inter-orb gap.
        int gap = dp(4);
        int preferredSlot = expandedDiameter(dp(52), orbZoom) + gap;
        int slot = Math.min(preferredSlot, sideWidth / 2);
        int diameter = restingDiameter(slot, gap, dp(52), orbZoom);
        placeOrb(profile, diameter, inset + (slot - diameter) / 2);
        placeOrb(settings, diameter, inset + slot + (slot - diameter) / 2);
        int bandHeight = Math.max(dp(52), expandedDiameter(diameter, orbZoom) + gap);
        if (getMinimumHeight() != bandHeight) setMinimumHeight(bandHeight);
        super.onMeasure(widthSpec, heightSpec);
    }

    private static void styleOrb(View orb) {
        View circle = orb.findViewById(R.id.search_orb);
        circle.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        SearchOrbView view = (SearchOrbView) orb;
        SearchOrbView.Colors colors = view.getOrbColors();
        view.setOrbColors(new SearchOrbView.Colors(0, 0, colors.iconColor));
        orb.setBackgroundResource(R.drawable.edify_glass_orb);
    }

    private void placeOrb(View orb, int diameter, int rightMargin) {
        LayoutParams params = (LayoutParams) orb.getLayoutParams();
        params.width = diameter;
        params.height = diameter;
        params.rightMargin = rightMargin;
        View circle = orb.findViewById(R.id.search_orb);
        ViewGroup.LayoutParams circleParams = circle.getLayoutParams();
        circleParams.width = diameter;
        circleParams.height = diameter;
    }

    static int expandedDiameter(int diameter, float zoom) {
        return (int) Math.ceil(diameter * zoom);
    }

    static int restingDiameter(int slot, int gap, int preferred, float zoom) {
        return Math.min(preferred, Math.max(0, (int) Math.floor((slot - gap) / zoom)));
    }

    static int sideSpace(int width, int preferred) {
        return Math.min(preferred, width / 4);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
