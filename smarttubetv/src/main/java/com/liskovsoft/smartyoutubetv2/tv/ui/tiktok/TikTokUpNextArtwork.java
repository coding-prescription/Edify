package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.graphics.drawable.Drawable;
import android.widget.ImageView;
import android.util.Log;
import android.view.View;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestManager;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.HttpException;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.bumptech.glide.request.target.CustomViewTarget;
import com.bumptech.glide.request.transition.Transition;

import java.util.Objects;

/** Binds artwork to the local queue entry and ignores results belonging to a previous binding. */
final class TikTokUpNextArtwork {
    interface Result {
        void show(Drawable drawable);
    }

    interface Images {
        void clear();
        void load(String url, Result result);
    }

    private final Result display;
    private final Images images;
    private String id;
    private String url;
    private int generation;

    TikTokUpNextArtwork(ImageView view, int width, int height) {
        this(image -> {
            view.setImageDrawable(image);
            view.setVisibility(image == null ? View.GONE : View.VISIBLE);
        }, new Images() {
            private RequestManager requests;

            @Override public void clear() {
                if (requests == null) return;
                requests.clear(view);
                requests = null;
            }

            @Override public void load(String url, Result result) {
                requests = Glide.with(view);
                requests.load(url).override(width, height).centerCrop()
                        .listener(new RequestListener<Drawable>() {
                            @Override public boolean onLoadFailed(@Nullable GlideException error, Object model,
                                    Target<Drawable> target, boolean first) {
                                Log.i(TikTokEmbed.TAG, "up-next image failed " + failureCategory(error));
                                return false;
                            }

                            @Override public boolean onResourceReady(Drawable image, Object model,
                                    Target<Drawable> target, DataSource source, boolean first) {
                                Log.i(TikTokEmbed.TAG, "up-next image decoded=" + image.getIntrinsicWidth()
                                        + "x" + image.getIntrinsicHeight() + " source=" + source);
                                return false;
                            }
                        }).into(new CustomViewTarget<ImageView, Drawable>(view) {
                    @Override public void onResourceReady(Drawable resource, @Nullable Transition<? super Drawable> transition) {
                        result.show(resource);
                    }

                    @Override public void onLoadFailed(@Nullable Drawable errorDrawable) {
                        result.show(null);
                    }

                    @Override protected void onResourceCleared(@Nullable Drawable placeholder) {
                        result.show(null);
                    }
                });
            }
        });
    }

    static String failureCategory(@Nullable GlideException error) {
        if (error != null) for (Throwable cause : error.getRootCauses()) {
            if (cause instanceof HttpException) return "http=" + ((HttpException) cause).getStatusCode();
            if ("android.graphics.ImageDecoder$DecodeException".equals(cause.getClass().getName())) return "decode";
        }
        return "transport-or-decode";
    }

    TikTokUpNextArtwork(Result display, Images images) {
        this.display = display;
        this.images = images;
    }

    void bind(TikTokInbox.Entry entry) {
        String nextId = entry == null ? null : entry.id;
        String nextUrl = entry == null || entry.thumbnail == null ? null : TikTokMetadata.thumbnail(entry.thumbnail);
        if (Objects.equals(id, nextId) && Objects.equals(url, nextUrl)) return;
        if (nextId != null && nextUrl == null) {
            Log.i(TikTokEmbed.TAG, "up-next image " + (entry.thumbnail == null ? "metadata-missing" : "url-rejected"));
        }
        id = nextId;
        url = nextUrl;
        int request = ++generation;
        images.clear();
        display.show(null);
        if (nextUrl != null) {
            images.load(nextUrl, image -> {
                if (generation == request) display.show(image);
            });
        }
    }
}
