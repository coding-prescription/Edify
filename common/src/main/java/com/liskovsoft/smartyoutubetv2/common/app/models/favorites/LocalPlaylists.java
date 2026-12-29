package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import io.reactivex.Observable;
import io.reactivex.Scheduler;
import io.reactivex.Single;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;
import io.reactivex.subjects.BehaviorSubject;
import io.reactivex.subjects.Subject;

/** Independent of account/profile state and of the Liked Songs database. */
public final class LocalPlaylists extends SQLiteOpenHelper {
    static final String DATABASE = "edify_local_playlists.db";
    private static final Scheduler STORAGE = Schedulers.from(Executors.newSingleThreadExecutor());
    private static LocalPlaylists instance;
    private final Subject<Long> changes = BehaviorSubject.createDefault(0L).toSerialized();

    public enum Mode {
        LOCAL, ACCOUNT, MERGE;

        public static Mode read(Context context) {
            return fromPreference(context.getSharedPreferences("edify_playlist_library", Context.MODE_PRIVATE)
                    .getString("mode", null));
        }

        static Mode fromPreference(String value) {
            if (LOCAL.name().equals(value)) return LOCAL;
            if (MERGE.name().equals(value)) return MERGE;
            return ACCOUNT;
        }

        public void save(Context context) {
            context.getSharedPreferences("edify_playlist_library", Context.MODE_PRIVATE)
                    .edit().putString("mode", name()).apply();
        }

        public boolean showLocal() {
            return this != ACCOUNT;
        }

        public boolean loadAccountInLocalScreen(boolean signedIn) {
            return this == MERGE && signedIn;
        }
    }

    public static final class Entry {
        public final long id;
        public final String name;
        public final long createdAt;
        public final String cover;

        public final int trackCount;

        Entry(long id, String name, long createdAt, String cover) {
            this(id, name, createdAt, cover, 0);
        }

        Entry(long id, String name, long createdAt, String cover, int trackCount) {
            this.trackCount = trackCount;
            this.id = id;
            this.name = name;
            this.createdAt = createdAt;
            this.cover = cover;
        }
    }

    public static LocalFavorites.SortOrder readSort(Context context) {
        return LocalFavorites.SortOrder.fromPreference(context.getSharedPreferences("edify_playlist_library", Context.MODE_PRIVATE)
                .getString("sort", null));
    }

    public static void saveSort(Context context, LocalFavorites.SortOrder order) {
        context.getSharedPreferences("edify_playlist_library", Context.MODE_PRIVATE)
                .edit().putString("sort", order.name()).apply();
    }

    LocalPlaylists(Context context) {
        super(context, DATABASE, null, 1);
    }

    public static synchronized LocalPlaylists get(Context context) {
        if (instance == null) instance = new LocalPlaylists(context.getApplicationContext());
        return instance;
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE playlists (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE tracks (playlist_id INTEGER NOT NULL REFERENCES playlists(id) ON DELETE CASCADE,"
                + " video_id TEXT NOT NULL, position INTEGER NOT NULL, title TEXT, artist TEXT, thumbnail TEXT,"
                + " duration_ms INTEGER, added_at INTEGER NOT NULL, PRIMARY KEY(playlist_id, video_id),"
                + " UNIQUE(playlist_id, position))");
    }

    void repairDuration(String id, long duration) {
        Single.fromCallable(() -> SavedDuration.fillMissing(getWritableDatabase(), "tracks", id, duration))
                .subscribeOn(STORAGE).subscribe(changed -> {
                    if (changed > 0) changes.onNext(0L);
                }, error -> android.util.Log.w("EdifySavedDuration", "Could not persist duration", error));
    }

    void repairArtwork(String id, String expected, String replacement) {
        Single.fromCallable(() -> SavedArtwork.replace(getWritableDatabase(), "tracks", id, expected, replacement))
                .subscribeOn(STORAGE).subscribe(changed -> {
                    if (changed > 0) changes.onNext(0L);
                }, error -> android.util.Log.w("EdifySavedArtwork", "Could not persist artwork reference"));
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("No local playlist migration for " + oldVersion);
    }

    public Observable<List<Entry>> observePlaylists() {
        return changes.switchMapSingle(id -> read(this::list)).observeOn(AndroidSchedulers.mainThread());
    }

    public static LocalFavorites.SortOrder readTrackSort(Context context, long id) {
        return LocalFavorites.SortOrder.fromPreference(context.getSharedPreferences("edify_playlist_library", Context.MODE_PRIVATE)
                .getString("track_sort_" + id, null));
    }

    public static void saveTrackSort(Context context, long id, LocalFavorites.SortOrder order) {
        context.getSharedPreferences("edify_playlist_library", Context.MODE_PRIVATE)
                .edit().putString("track_sort_" + id, order.name()).apply();
    }

    public Observable<LocalFavorites.Library> observeTrackLibrary(long id, String untitled) {
        return changes.startWith(id).filter(changed -> changed == 0 || changed == id)
                .switchMapSingle(changed -> read(() -> sortedTracks(id, untitled)))
                .observeOn(AndroidSchedulers.mainThread());
    }

    LocalFavorites.Library sortedTracks(long id, String untitled) {
        List<LocalFavorites.Entry> entries = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("tracks",
                new String[]{"video_id", "title", "artist", "thumbnail", "duration_ms", "added_at"},
                "playlist_id=?", args(id), null, null, null)) {
            while (cursor.moveToNext()) {
                boolean missingTitle = cursor.isNull(1);
                Video song = Video.fromLocalFavorite(cursor.getString(0), missingTitle ? untitled : cursor.getString(1),
                        cursor.getString(2), cursor.getString(3), cursor.isNull(4) ? -1 : cursor.getLong(4));
                entries.add(new LocalFavorites.Entry(song, missingTitle, cursor.getLong(5)));
            }
        }
        return new LocalFavorites.Library(entries);
    }

    public Observable<List<Video>> observeTracks(long id, String untitled) {
        return changes.startWith(id).filter(changed -> changed == 0 || changed == id)
                .switchMapSingle(changed -> read(() -> tracks(id, untitled)))
                .observeOn(AndroidSchedulers.mainThread());
    }

    public Single<List<Entry>> playlists() {
        return read(this::list).observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Long> create(String name) {
        return read(() -> createEntry(name)).observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Boolean> rename(long id, String name) {
        return read(() -> renameEntry(id, name)).observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Boolean> delete(long id) {
        return read(() -> deleteEntry(id)).observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Boolean> add(long id, Video video) {
        String videoId = video.videoId;
        String title = LocalFavorites.present(video.title) != null ? video.title : video.getTitleFull();
        String artist = LocalFavorites.present(video.author) != null ? video.author : video.getAuthor();
        String thumbnail = SavedArtwork.forStorage(video);
        long duration = SavedDuration.forStorage(video);
        return read(() -> insertTrack(id, videoId, title, artist, thumbnail, duration))
                .observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Boolean> remove(long id, String videoId) {
        return read(() -> removeTrack(id, videoId)).observeOn(AndroidSchedulers.mainThread());
    }

    private static <T> Single<T> read(Callable<T> work) {
        return Single.fromCallable(work).subscribeOn(STORAGE);
    }

    long createEntry(String name) {
        ContentValues values = new ContentValues();
        values.put("name", requireName(name));
        values.put("created_at", System.currentTimeMillis());
        long id = getWritableDatabase().insertOrThrow("playlists", null, values);
        changes.onNext(id);
        return id;
    }

    boolean renameEntry(long id, String name) {
        ContentValues values = new ContentValues();
        values.put("name", requireName(name));
        boolean changed = getWritableDatabase().update("playlists", values, "id=?", args(id)) != 0;
        if (changed) changes.onNext(id);
        return changed;
    }

    boolean deleteEntry(long id) {
        boolean changed = getWritableDatabase().delete("playlists", "id=?", args(id)) != 0;
        if (changed) changes.onNext(id);
        return changed;
    }

    List<Entry> list() {
        List<Entry> entries = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id, name, created_at, (SELECT thumbnail FROM tracks WHERE playlist_id=playlists.id"
                        + " AND thumbnail IS NOT NULL ORDER BY position LIMIT 1), (SELECT COUNT(*) FROM tracks WHERE playlist_id=playlists.id)"
                        + " FROM playlists ORDER BY created_at, id",
                null)) {
            while (cursor.moveToNext()) entries.add(new Entry(cursor.getLong(0), cursor.getString(1),
                    cursor.getLong(2), cursor.getString(3), cursor.getInt(4)));
        }
        return entries;
    }

    List<Video> tracks(long id, String untitled) {
        List<Video> tracks = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("tracks",
                new String[]{"video_id", "title", "artist", "thumbnail", "duration_ms"},
                "playlist_id=?", args(id), null, null, "position")) {
            while (cursor.moveToNext()) {
                tracks.add(Video.fromLocalFavorite(cursor.getString(0), cursor.isNull(1) ? untitled : cursor.getString(1),
                        cursor.getString(2), cursor.getString(3), cursor.isNull(4) ? -1 : cursor.getLong(4)));
            }
        }
        return tracks;
    }

    boolean insertTrack(long id, String videoId, String title, String artist, String thumbnail, long duration) {
        if (LocalFavorites.present(videoId) == null) throw new IllegalArgumentException("Missing video ID");
        SQLiteDatabase db = getWritableDatabase();
        boolean added;
        db.beginTransaction();
        try {
            long position;
            try (Cursor cursor = db.rawQuery("SELECT COALESCE(MAX(position), -1) + 1 FROM tracks WHERE playlist_id=?", args(id))) {
                cursor.moveToFirst();
                position = cursor.getLong(0);
            }
            ContentValues values = new ContentValues();
            values.put("playlist_id", id);
            values.put("video_id", videoId);
            values.put("position", position);
            values.put("title", LocalFavorites.present(title));
            values.put("artist", LocalFavorites.present(artist));
            values.put("thumbnail", LocalFavorites.safeThumbnail(thumbnail));
            if (SavedDuration.isFinite(duration)) values.put("duration_ms", duration);
            values.put("added_at", System.currentTimeMillis());
            added = db.insertWithOnConflict("tracks", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1;
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        if (added) changes.onNext(id);
        return added;
    }

    boolean removeTrack(long id, String videoId) {
        boolean changed = getWritableDatabase().delete("tracks", "playlist_id=? AND video_id=?",
                new String[]{String.valueOf(id), videoId}) != 0;
        if (changed) changes.onNext(id);
        return changed;
    }

    private static String requireName(String name) {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) throw new IllegalArgumentException("Empty playlist name");
        return trimmed;
    }

    private static String[] args(long id) {
        return new String[]{String.valueOf(id)};
    }
}
