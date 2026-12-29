package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.Objects;
import java.util.concurrent.Executors;

final class EdifyNowPlayingButton extends LinearLayout {
    static final int ARTWORK_SIZE_DP = 40;
    static final int ARTWORK_INSET_DP = 9;
    static final int ARTWORK_RADIUS_DP = 12;
    private static final java.util.concurrent.Executor COLORS = Executors.newSingleThreadExecutor();
    private static final int[] DEFAULT_PALETTE = {0xe8252d3b, 0xd9252d3b};
    private static final LruCache<String, int[]> COLOR_CACHE = new LruCache<>(32);
    private final TextView title;
    private final TextView artist;
    private final ImageView artwork;
    private final com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyWaveform waveform;
    private CustomTarget<Bitmap> target;
    private String currentId;
    private String currentUrl;
    private Object artworkBinding;
    private final int[] renderedPalette = DEFAULT_PALETTE.clone();
    private final GradientDrawable restingGlass;
    private final GradientDrawable focusedGlass;
    private ValueAnimator tintTransition;
    private Runnable beforeOpen;

    EdifyNowPlayingButton(Context context) {
        super(context);
        setId(R.id.edify_now_playing);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(ARTWORK_INSET_DP), 0, dp(8), 0);
        setFocusable(true);
        setClickable(true);
        setOnClickListener(v -> {
            ViewManager manager = ViewManager.instance(context);
            if (PlaybackPresenter.instance(context).getReturnableVideo() != null && !manager.isNewViewPending()) {
                if (beforeOpen != null) beforeOpen.run();
                EdifyForegroundHeader.requestPlaybackEntry();
                manager.startView(PlaybackView.class);
            }
        });

        artwork = new ImageView(context);
        artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.setBackground(artworkBackground());
        if (android.os.Build.VERSION.SDK_INT >= 21) artwork.setClipToOutline(true);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(artwork, new LayoutParams(dp(ARTWORK_SIZE_DP), dp(ARTWORK_SIZE_DP)));
        LinearLayout text = new LinearLayout(context);
        text.setOrientation(VERTICAL);
        LayoutParams remaining = new LayoutParams(0, -2, 1);
        remaining.leftMargin = dp(8);
        addView(text, remaining);
        title = label(14, Color.WHITE);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        artist = label(12, ContextCompat.getColor(context, R.color.edify_glass_secondary));
        text.addView(title);
        text.addView(artist);
        waveform = new com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyWaveform(context, Color.WHITE);
        waveform.setAlpha(.75f);
        waveform.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams wave = new LayoutParams(dp(14), dp(16));
        wave.leftMargin = dp(5);
        addView(waveform, wave);
        restingGlass = glass(ContextCompat.getColor(context, R.color.edify_glass_border));
        focusedGlass = glass(ContextCompat.getColor(context, R.color.edify_glass_focus));
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, focusedGlass);
        states.addState(new int[0], restingGlass);
        setBackground(states);
        setVisibility(GONE);
    }

    void setBeforeOpen(Runnable beforeOpen) {
        this.beforeOpen = beforeOpen;
    }

    void update(Video video, boolean playing) {
        waveform.setMoving(video != null && playing);
        if (video == null) {
            clear();
            applyPalette(DEFAULT_PALETTE[0], DEFAULT_PALETTE[1]);
            title.setText(null);
            artist.setText(null);
            currentId = null;
            setContentDescription(null);
            setVisibility(GONE);
            return;
        }
        boolean sameTrack = Objects.equals(currentId, video.videoId);
        if (!sameTrack || !TextUtils.isEmpty(video.getTitle())) title.setText(video.getTitle());
        if (!sameTrack || !TextUtils.isEmpty(video.getAuthor())) artist.setText(video.getAuthor());
        setContentDescription(getResources().getString(R.string.edify_now_playing_description,
                title.getText(), artist.getText()));
        setVisibility(VISIBLE);
        String url = video.getCardImageUrl();
        if (TextUtils.isEmpty(url) && sameTrack && currentUrl != null) return;
        if (TextUtils.isEmpty(url) && video.videoId != null && video.videoId.matches("[A-Za-z0-9_-]{11}")) {
            url = "https://i.ytimg.com/vi/" + video.videoId + "/mqdefault.jpg";
        }
        currentId = video.videoId;
        if (sameTrack && Objects.equals(url, currentUrl)) return;

        clear();
        currentUrl = url;
        if (url == null) {
            transitionTo(DEFAULT_PALETTE);
            return;
        }
        String image = url;
        int[] cached = COLOR_CACHE.get(image);
        if (cached != null) transitionTo(cached);
        Object request = new Object();
        artworkBinding = request;
        target = new CustomTarget<Bitmap>(dp(ARTWORK_SIZE_DP), dp(ARTWORK_SIZE_DP)) {
            @Override public void onResourceReady(@NonNull Bitmap bitmap,
                                                   @Nullable Transition<? super Bitmap> transition) {
                if (!isCurrent(artworkBinding, request)) return;
                artwork.setImageBitmap(bitmap);
                if (cached != null) return;
                // Glide owns the bitmap. Copy this display-sized pixel buffer before it can be recycled.
                int width = bitmap.getWidth(), height = bitmap.getHeight();
                int[] pixels = new int[width * height];
                bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
                COLORS.execute(() -> {
                    int[] palette = EdifyArtworkColor.headerPalette(pixels);
                    COLOR_CACHE.put(image, palette);
                    post(() -> {
                        if (isCurrent(artworkBinding, request)) transitionTo(palette);
                    });
                });
            }

            @Override public void onLoadFailed(@Nullable Drawable errorDrawable) {
                if (isCurrent(artworkBinding, request) && cached == null) transitionTo(DEFAULT_PALETTE);
            }

            @Override public void onLoadCleared(@Nullable Drawable placeholder) {
                if (isCurrent(artworkBinding, request)) artwork.setImageDrawable(placeholder);
            }
        };
        Glide.with(this).asBitmap().load(image).override(dp(ARTWORK_SIZE_DP), dp(ARTWORK_SIZE_DP)).centerCrop()
                .disallowHardwareConfig().into(target);
    }

    void clear() {
        artworkBinding = null;
        cancelTintTransition();
        if (target != null) Glide.with(getContext().getApplicationContext()).clear(target);
        target = null;
        currentUrl = null;
        artwork.setImageResource(R.drawable.card_placeholder);
    }

    static boolean isCurrent(Object owner, Object request) {
        return request != null && request == owner;
    }

    private TextView label(int size, int color) {
        TextView label = new TextView(getContext());
        label.setTextColor(color);
        label.setTextSize(size);
        label.setSingleLine();
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return label;
    }

    private void transitionTo(int[] palette) {
        cancelTintTransition();
        int top = renderedPalette[0];
        int bottom = renderedPalette[1];
        if (top == palette[0] && bottom == palette[1]) return;
        tintTransition = ValueAnimator.ofFloat(0f, 1f);
        tintTransition.setDuration(280);
        tintTransition.addUpdateListener(animation -> {
            float fraction = animation.getAnimatedFraction();
            applyPalette(ColorUtils.blendARGB(top, palette[0], fraction),
                    ColorUtils.blendARGB(bottom, palette[1], fraction));
        });
        tintTransition.start();
    }

    private void cancelTintTransition() {
        if (tintTransition == null) return;
        tintTransition.cancel();
        tintTransition = null;
    }

    private void applyPalette(int top, int bottom) {
        renderedPalette[0] = top;
        renderedPalette[1] = bottom;
        restingGlass.setColors(renderedPalette);
        focusedGlass.setColors(renderedPalette);
    }

    private GradientDrawable glass(int border) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, renderedPalette);
        shape.setCornerRadius(dp(32));
        shape.setStroke(dp(1), border);
        return shape;
    }

    private GradientDrawable artworkBackground() {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(EdifyArtworkColor.FALLBACK);
        shape.setCornerRadius(dp(ARTWORK_RADIUS_DP));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
