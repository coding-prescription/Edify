package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.SystemClock;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.SavedArtwork;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.List;

/** Loads display-sized images. A recycled row cannot apply or persist an earlier binding's result. */
public final class SavedArtworkLoader {
    private static final String TAG = "EdifySavedArtwork";
    private static final long FAILURE_COOLDOWN = 15 * 60 * 1000L;
    private static final LruCache<String, Long> failures = new LruCache<>(128);
    private static final LruCache<String, String> verified = new LruCache<>(64);

    private SavedArtworkLoader() {}

    public static void bind(ImageView view, Video song, int widthDp, int heightDp) {
        Glide.with(view).clear(view);
        view.setImageResource(R.drawable.card_placeholder);
        Object binding = new Object();
        view.setTag(R.id.edify_saved_artwork_request, binding);
        String id = song.videoId;
        String stored = song.getCardImageUrl();
        List<String> candidates = SavedArtwork.candidates(id, stored, id == null ? null : verified.get(id));
        float density = view.getResources().getDisplayMetrics().density;
        load(view, binding, id, stored, candidates, 0, Math.round(widthDp * density), Math.round(heightDp * density));
    }

    private static void load(ImageView view, Object binding, String id, String stored,
                             List<String> candidates, int start, int width, int height) {
        if (!isCurrent(view.getTag(R.id.edify_saved_artwork_request), binding)) return;
        int index = start;
        long now = SystemClock.elapsedRealtime();
        while (index < candidates.size()) {
            Long retry = failures.get(candidates.get(index));
            if (retry == null || retry <= now) break;
            index++;
        }
        if (index == candidates.size()) {
            if (start == 0 && candidates.isEmpty()) Log.d(TAG, "No safe artwork reference");
            view.setImageResource(R.drawable.card_placeholder);
            return;
        }

        String url = candidates.get(index);
        int next = index + 1;
        Glide.with(view).asBitmap().load(url).override(width, height).centerCrop().disallowHardwareConfig()
                .placeholder(R.drawable.card_placeholder)
                .listener(new RequestListener<Bitmap>() {
                    @Override public boolean onLoadFailed(@Nullable GlideException error, Object model,
                                                          Target<Bitmap> target, boolean first) {
                        return failed("Image request failed");
                    }

                    @Override public boolean onResourceReady(Bitmap bitmap, Object model, Target<Bitmap> target,
                                                            DataSource source, boolean first) {
                        if (!isCurrent(view.getTag(R.id.edify_saved_artwork_request), binding)) return true;
                        if (flatGray(bitmap)) return failed("Flat gray image rejected");
                        failures.remove(url);
                        if (id != null) verified.put(id, url);
                        if (!url.equals(stored)) SavedArtwork.repair(view.getContext(), id, stored, url);
                        return false;
                    }

                    private boolean failed(String reason) {
                        if (!isCurrent(view.getTag(R.id.edify_saved_artwork_request), binding)) return true;
                        failures.put(url, SystemClock.elapsedRealtime() + FAILURE_COOLDOWN);
                        Log.d(TAG, reason);
                        // Glide cannot start a replacement request from inside its listener.
                        view.post(() -> load(view, binding, id, stored, candidates, next, width, height));
                        return true;
                    }
                }).into(view);
    }

    static boolean isCurrent(Object tagged, Object request) {
        return request != null && request == tagged;
    }

    private static boolean flatGray(Bitmap bitmap) {
        int sample = bitmap.getPixel(bitmap.getWidth() / 2, bitmap.getHeight() / 2);
        int gray = Color.red(sample);
        if (gray < 35 || gray > 220 || Math.abs(gray - Color.green(sample)) > 2
                || Math.abs(gray - Color.blue(sample)) > 2) return false;
        for (int y = 1; y <= 5; y++) {
            for (int x = 1; x <= 5; x++) {
                int pixel = bitmap.getPixel(x * bitmap.getWidth() / 6, y * bitmap.getHeight() / 6);
                if (Math.abs(gray - Color.red(pixel)) > 2 || Math.abs(gray - Color.green(pixel)) > 2
                        || Math.abs(gray - Color.blue(pixel)) > 2) return false;
            }
        }
        return true;
    }

    public static void clear(ImageView view) {
        view.setTag(R.id.edify_saved_artwork_request, null);
        Glide.with(view.getContext().getApplicationContext()).clear(view);
    }
}
