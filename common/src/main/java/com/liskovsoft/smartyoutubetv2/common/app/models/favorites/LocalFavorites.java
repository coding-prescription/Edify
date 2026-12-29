package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.net.URI;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;

import io.reactivex.Observable;
import io.reactivex.Scheduler;
import io.reactivex.Single;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;
import io.reactivex.subjects.BehaviorSubject;
import io.reactivex.subjects.Subject;

/** App-wide library. Neither the DB name nor the rows depend on the selected account/profile. */
public final class LocalFavorites extends SQLiteOpenHelper {
    static final String DATABASE = "edify_local_likes.db";
    private static final String SORT_KEY = "edify_local_library_sort";
    private static final String TABLE = "favorites";
    private static final String[] COLUMNS = {"video_id", "title", "artist", "thumbnail", "duration_ms", "added_at"};
    private static final Scheduler STORAGE = Schedulers.from(Executors.newSingleThreadExecutor());
    private static LocalFavorites instance;

    private final Subject<String> changes = BehaviorSubject.createDefault("").toSerialized();

    LocalFavorites(Context context) {
        super(context, DATABASE, null, 1);
    }

    public static boolean isEnabled(Context context) {
        return "org.smarttube.beta".equals(context.getPackageName());
    }

    public static synchronized LocalFavorites get(Context context) {
        if (instance == null) instance = new LocalFavorites(context.getApplicationContext());
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE favorites (video_id TEXT PRIMARY KEY NOT NULL, title TEXT, artist TEXT, "
                + "thumbnail TEXT, duration_ms INTEGER, added_at INTEGER NOT NULL)");
    }

    void repairDuration(String id, long duration) {
        Single.fromCallable(() -> SavedDuration.fillMissing(getWritableDatabase(), TABLE, id, duration))
                .subscribeOn(STORAGE).subscribe(changed -> {
                    if (changed > 0) changes.onNext(id);
                }, error -> android.util.Log.w("EdifySavedDuration", "Could not persist duration", error));
    }

    void repairArtwork(String id, String expected, String replacement) {
        Single.fromCallable(() -> SavedArtwork.replace(getWritableDatabase(), TABLE, id, expected, replacement))
                .subscribeOn(STORAGE).subscribe(changed -> {
                    if (changed > 0) changes.onNext(id);
                }, error -> android.util.Log.w("EdifySavedArtwork", "Could not persist artwork reference"));
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("No local favorites migration for " + oldVersion);
    }

    public Observable<Boolean> observeLiked(String videoId) {
        return changes.startWith("").filter(id -> id.isEmpty() || videoId.equals(id))
                .switchMapSingle(id -> Single.fromCallable(() -> contains(videoId)).subscribeOn(STORAGE))
                .distinctUntilChanged()
                .observeOn(AndroidSchedulers.mainThread());
    }

    public Observable<Library> observeLibrary(String untitled) {
        return changes.switchMapSingle(id -> Single.fromCallable(() -> library(untitled)).subscribeOn(STORAGE))
                .observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Boolean> toggle(Video video) {
        return writeVideo(video, false);
    }

    public Single<Boolean> add(Video video) {
        return writeVideo(video, true);
    }

    private Single<Boolean> writeVideo(Video video, boolean onlyAdd) {
        // Snapshot on the calling thread. Playback can mutate the original Video during recovery.
        String id = video.videoId;
        String title = present(video.title) != null ? video.title : video.getTitleFull();
        String artist = present(video.author) != null ? video.author : video.getAuthor();
        String thumbnail = SavedArtwork.forStorage(video);
        long duration = SavedDuration.forStorage(video);
        return Single.fromCallable(() -> onlyAdd
                        ? add(id, title, artist, thumbnail, duration)
                        : toggle(id, title, artist, thumbnail, duration))
                .subscribeOn(STORAGE)
                .observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Boolean> remove(String videoId) {
        return Single.fromCallable(() -> {
            boolean removed = delete(getWritableDatabase(), videoId);
            if (removed) changes.onNext(videoId);
            return removed;
        }).subscribeOn(STORAGE).observeOn(AndroidSchedulers.mainThread());
    }

    boolean contains(String id) {
        try (Cursor cursor = getReadableDatabase().query(TABLE, new String[]{"video_id"},
                "video_id = ?", new String[]{id}, null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    // This is a view preference, independent of membership, added_at and active queues.
    private static final String MANUAL = "manual_likes_ids";
    private static final String CUSTOM = "CUSTOM";

    private static SharedPreferences ordering(Context context) {
        return context.getSharedPreferences("edify_local_library", Context.MODE_PRIVATE);
    }

    public static boolean hasCustomOrder(Context context) {
        return ordering(context).contains(MANUAL);
    }

    public static boolean usesCustomOrder(Context context) {
        return CUSTOM.equals(ordering(context).getString(SORT_KEY, null));
    }

    public static void saveCustomOrder(Context context, List<String> ids) {
        SharedPreferences.Editor edit = ordering(context).edit();
        if (ids != null) edit.putString(MANUAL, new org.json.JSONArray(ids).toString());
        edit.putString(SORT_KEY, CUSTOM).apply();
    }

    public static List<Video> displaySongs(Context context, Library library) {
        if (!usesCustomOrder(context)) return library.songs(SortOrder.read(context));
        // Ignore removed IDs and append new likes deterministically, oldest first.
        List<Video> songs = library.songs(SortOrder.OLDEST);
        java.util.Map<String, Video> remaining = new java.util.LinkedHashMap<>();
        for (Video song : songs) remaining.put(song.videoId, song);
        List<Video> ordered = new ArrayList<>(songs.size());
        try {
            org.json.JSONArray ids = new org.json.JSONArray(ordering(context).getString(MANUAL, "[]"));
            for (int i = 0; i < ids.length(); i++) {
                Video song = remaining.remove(ids.optString(i));
                if (song != null) ordered.add(song);
            }
        } catch (org.json.JSONException malformed) {
            return songs;
        }
        ordered.addAll(remaining.values());
        return ordered;
    }

    public enum SortOrder {
        ALPHABETICAL, NEWEST, OLDEST;

        public static SortOrder read(Context context) {
            String value = context.getSharedPreferences("edify_local_library", Context.MODE_PRIVATE)
                    .getString(SORT_KEY, null);
            return fromPreference(value);
        }

        static SortOrder fromPreference(String value) {
            if (NEWEST.name().equals(value)) return NEWEST;
            if (OLDEST.name().equals(value)) return OLDEST;
            return ALPHABETICAL;
        }

        public void save(Context context) {
            context.getSharedPreferences("edify_local_library", Context.MODE_PRIVATE)
                    .edit().putString(SORT_KEY, name()).apply();
        }
    }

    public static final class Library {
        private final List<Entry> alphabetical;
        private final List<Entry> newest;
        private final List<Entry> oldest;
        private final long knownDurationMs;
        private final int timedSongs;

        Library(List<Entry> entries) {
            long total = 0;
            int timed = 0;
            for (Entry entry : entries) {
                long duration = entry.song.getDurationMs();
                if (SavedDuration.isFinite(duration) && duration >= 1000 && Long.MAX_VALUE - total >= duration) {
                    total += duration;
                    timed++;
                }
            }
            knownDurationMs = total;
            timedSongs = timed;
            Collator collator = Collator.getInstance();
            collator.setStrength(Collator.SECONDARY);
            alphabetical = new ArrayList<>(entries);
            Collections.sort(alphabetical, (left, right) -> {
                if (left.untitled != right.untitled) return left.untitled ? 1 : -1;
                int compared = collator.compare(left.song.title, right.song.title);
                return compared != 0 ? compared : left.song.videoId.compareTo(right.song.videoId);
            });
            newest = new ArrayList<>(entries);
            Collections.sort(newest, (left, right) -> compareByDate(left, right, true));
            oldest = entries;
            Collections.sort(oldest, (left, right) -> compareByDate(left, right, false));
        }

        private static int compareByDate(Entry left, Entry right, boolean descending) {
            int compared = descending ? Long.compare(right.addedAt, left.addedAt)
                    : Long.compare(left.addedAt, right.addedAt);
            return compared != 0 ? compared : left.song.videoId.compareTo(right.song.videoId);
        }

        public int songCount() { return alphabetical.size(); }

        public int timedSongs() { return timedSongs; }

        public long knownDurationMs() { return knownDurationMs; }

        public List<Video> songs(SortOrder order) {
            List<Entry> entries = order == SortOrder.NEWEST ? newest
                    : order == SortOrder.OLDEST ? oldest : alphabetical;
            List<Video> result = new ArrayList<>(entries.size());
            // Separate display models keep their browse group (and visible queue ordering) until recycled.
            for (Entry entry : entries) {
                Video song = entry.song;
                Video row = song.copy();
                row.author = song.author;
                row.badge = song.badge;
                result.add(row);
            }
            return result;
        }
    }

    static final class Entry {
        final Video song;
        final boolean untitled;
        final long addedAt;

        Entry(Video song, boolean untitled, long addedAt) {
            this.song = song;
            this.untitled = untitled;
            this.addedAt = addedAt;
        }
    }

    List<Video> songs(String untitled) {
        return library(untitled).songs(SortOrder.ALPHABETICAL);
    }

    Library library(String untitled) {
        List<Entry> entries = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(TABLE, COLUMNS, null, null, null, null, null)) {
            while (cursor.moveToNext()) {
                String title = cursor.getString(1);
                Video song = Video.fromLocalFavorite(cursor.getString(0), title == null ? untitled : title,
                        cursor.getString(2), cursor.getString(3), cursor.isNull(4) ? -1 : cursor.getLong(4));
                entries.add(new Entry(song, title == null, cursor.getLong(5)));
            }
        }
        return new Library(entries);
    }

    boolean toggle(String id, String title, String artist, String thumbnail, long duration) {
        if (present(id) == null) throw new IllegalArgumentException("Missing video ID");
        SQLiteDatabase db = getWritableDatabase();
        boolean liked;
        db.beginTransaction();
        try {
            liked = !delete(db, id);
            if (liked) {
                db.insertOrThrow(TABLE, null, values(id, title, artist, thumbnail, duration));
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        changes.onNext(id);
        return liked;
    }

    boolean add(String id, String title, String artist, String thumbnail, long duration) {
        if (present(id) == null) throw new IllegalArgumentException("Missing video ID");
        boolean added = getWritableDatabase().insertWithOnConflict(TABLE, null,
                values(id, title, artist, thumbnail, duration), SQLiteDatabase.CONFLICT_IGNORE) != -1;
        if (added) changes.onNext(id);
        return added;
    }

    private static ContentValues values(String id, String title, String artist, String thumbnail, long duration) {
        ContentValues values = new ContentValues();
        values.put("video_id", id);
        values.put("title", present(title));
        values.put("artist", present(artist));
        values.put("thumbnail", safeThumbnail(thumbnail));
        if (SavedDuration.isFinite(duration)) values.put("duration_ms", duration);
        values.put("added_at", System.currentTimeMillis());
        return values;
    }

    private static boolean delete(SQLiteDatabase db, String id) {
        return db.delete(TABLE, "video_id = ?", new String[]{id}) != 0;
    }

    static String present(String value) {
        return value == null || value.trim().isEmpty() ? null : value;
    }

    static String safeThumbnail(String value) {
        if (value == null) return null;
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getUserInfo() != null
                    || uri.getPort() != -1) return null;
            if (!host.matches("i[0-9]?\\.ytimg\\.com|yt[0-9]\\.ggpht\\.com|lh[0-9]\\.googleusercontent\\.com")) {
                return null;
            }
            String path = uri.getRawPath();
            return path == null || path.isEmpty() ? null : "https://" + host + path;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
