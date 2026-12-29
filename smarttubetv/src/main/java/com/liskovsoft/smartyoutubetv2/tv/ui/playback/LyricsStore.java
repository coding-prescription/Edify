package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.os.SystemClock;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

final class LyricsStore {
    private static final Executor WORKER = Executors.newSingleThreadExecutor();
    private static final String TAG = "EdifyLyrics";
    private static long nextRequest;
    private static OkHttpClient client;
    private static final LinkedHashMap<Long, Lyrics> records = new LinkedHashMap<>(16, .75f, true);
    private static final LinkedHashMap<String, Entry> cache = new LinkedHashMap<>(16, .75f, true);
    interface Provider {
        Lyrics lookup(Lyrics.Query query, String video) throws Exception;
    }

    private final Executor worker;
    private final Provider provider;

    LyricsStore() {
        worker = WORKER;
        provider = this::lookup;
    }

    LyricsStore(Executor worker, Provider provider) {
        this.worker = worker;
        this.provider = provider;
    }

    private volatile String wanted;
    private volatile Entry ready;

    static final class Entry {
        final String video;
        final Lyrics lyrics;
        final long expires;

        Entry(String video, Lyrics lyrics) {
            this.video = video;
            this.lyrics = lyrics;
            expires = lyrics == Lyrics.MISSING ? SystemClock.elapsedRealtime() + 120000 : Long.MAX_VALUE;
        }
    }

    void reset() {
        wanted = null;
        ready = null;
    }

    Lyrics current(String video, String title, String author, long duration) {
        if (video == null || duration > 3600000) return Lyrics.MISSING;
        if (!video.equals(wanted)) {
            reset();
            if (duration < 1000) return Lyrics.LOADING;
            if (title == null || title.trim().isEmpty()) return Lyrics.MISSING;
            wanted = video;
            worker.execute(() -> {
                if (!video.equals(wanted)) return;
                Entry entry = cache.get(video);
                if (entry == null || entry.expires <= SystemClock.elapsedRealtime()) {
                    Lyrics lyrics = Lyrics.MISSING;
                    try {
                        Lyrics.Query query = new Lyrics.Query(title, author == null ? "" : author, "", Math.round(duration / 1000f));
                        lyrics = provider.lookup(query, video);
                        if (lyrics == null) return;
                        Log.d(TAG, "match=" + (lyrics == Lyrics.MISSING ? "none" : query.credited ? "credited" : "channel")
                                + " state=" + (lyrics.message == null ? "synchronized" : lyrics.message));
                    } catch (Exception failure) {
                        Log.w(TAG, "Lookup failed: " + failure.getClass().getSimpleName());
                    }
                    // Multiple uploads may resolve to one record. Share parsed lines only
                    // after the upload independently passes the version and duration checks.
                    if (lyrics.record > 0) {
                        Lyrics existing = records.get(lyrics.record);
                        if (existing != null) lyrics = existing;
                        else records.put(lyrics.record, lyrics);
                        if (records.size() > 12) records.remove(records.keySet().iterator().next());
                    }
                    entry = new Entry(video, lyrics);
                    cache.put(video, entry);
                    if (cache.size() > 12) cache.remove(cache.keySet().iterator().next());
                }
                accept(entry);
            });
        }
        Entry entry = ready;
        return entry != null && video.equals(entry.video) ? entry.lyrics : Lyrics.LOADING;
    }

    void accept(Entry entry) {
        if (entry.video.equals(wanted)) ready = entry;
    }

    private Lyrics lookup(Lyrics.Query query, String video) throws Exception {
        if (query.artist.isEmpty() || query.title.isEmpty()) return Lyrics.MISSING;
        if (query.credited) {
            String exact = request(query, true);
            if (exact != null) {
                Lyrics match = query.choose(new JSONArray().put(new JSONObject(exact)));
                if (match != Lyrics.MISSING) return match;
            }
        }
        if (!video.equals(wanted)) return null;
        String results = request(query, false);
        return results == null ? Lyrics.MISSING : query.choose(new JSONArray(results));
    }

    // Only the serial worker accesses the anonymous client and provider cooldown.
    private static String request(Lyrics.Query query, boolean exact) throws Exception {
        if (client == null) client = new OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS).readTimeout(6, TimeUnit.SECONDS).followRedirects(false).retryOnConnectionFailure(false).build();
        long wait = nextRequest - SystemClock.elapsedRealtime();
        if (wait > 500) throw new IOException();
        if (wait > 0) Thread.sleep(wait);
        HttpUrl.Builder url = HttpUrl.parse("https://lrclib.net/api/" + (exact ? "get" : "search")).newBuilder()
                .addQueryParameter("track_name", query.title);
        if (exact || query.credited) url.addQueryParameter("artist_name", query.artist);
        if (exact) {
            url.addQueryParameter("duration", String.valueOf(query.seconds));
            if (!query.album.isEmpty()) url.addQueryParameter("album_name", query.album);
        }
        Request request = new Request.Builder().url(url.build()).header("User-Agent", "Edify/32.87").build();
        try (Response response = client.newCall(request).execute()) {
            if (response.code() == 404) return null;
            if (!response.isSuccessful()) {
                Log.w(TAG, "HTTP " + response.code());
                if (response.code() == 429 || response.code() == 503) {
                    long seconds = 60;
                    try {
                        seconds = Integer.parseInt(response.header("Retry-After"));
                    } catch (NumberFormatException ignored) {}
                    nextRequest = SystemClock.elapsedRealtime() + Math.max(1, seconds) * 1000L;
                }
                throw new IOException();
            }
            if (!response.header("Content-Type", "").startsWith("application/json")
                    || response.body().source().request(2097153)) throw new IOException();
            return response.body().string();
        } finally {
            nextRequest = Math.max(nextRequest, SystemClock.elapsedRealtime() + 300);
        }
    }
}
