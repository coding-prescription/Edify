package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

final class TikTokMetadata {
    private static final long MAX_RESPONSE = 32 * 1024;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(24), new ThreadPoolExecutor.DiscardPolicy());
    private final OkHttpClient client;

    TikTokMetadata(OkHttpClient client) {
        this.client = client;
    }

    void fetch(TikTokInbox inbox, TikTokLinks.Post post) {
        worker.execute(() -> {
            HttpUrl endpoint = HttpUrl.parse(TikTokLinks.ORIGIN + "/oembed").newBuilder()
                    .addQueryParameter("url", post.url).build();
            try (Response response = client.newCall(new Request.Builder().url(endpoint).build()).execute()) {
                if (!response.isSuccessful() || response.body() == null
                        || response.body().source().request(MAX_RESPONSE + 1)) return;
                JSONObject data = new JSONObject(response.body().string());
                if (!"video".equals(data.optString("type"))
                        || !post.id.equals(data.optString("embed_product_id", post.id))) return;
                inbox.updateMetadata(post.id, clean(data, "title", 512), clean(data, "author_name", 100),
                        thumbnail(data.optString("thumbnail_url")));
            } catch (IOException | org.json.JSONException | RuntimeException ignored) {
                // Metadata is optional. The original submission has already been saved.
            }
        });
    }

    private static String clean(JSONObject data, String key, int limit) {
        Object value = data.opt(key);
        if (!(value instanceof String)) return null;
        String text = ((String) value).trim();
        return text.isEmpty() ? null : text.substring(0, Math.min(limit, text.length()));
    }

    static String thumbnail(String value) {
        if (value.length() > 2048) return null;
        HttpUrl url = HttpUrl.parse(value);
        if (url == null || !url.isHttps() || url.port() != 443 || !url.username().isEmpty()
                || !url.password().isEmpty()) return null;
        String host = url.host();
        return host.endsWith(".tiktokcdn.com") || host.endsWith(".tiktokcdn-us.com")
                || host.endsWith(".tiktokcdn-eu.com") ? url.toString() : null;
    }
}
