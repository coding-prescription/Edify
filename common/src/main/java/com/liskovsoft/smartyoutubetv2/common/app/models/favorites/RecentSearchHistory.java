package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter;

import java.util.ArrayList;
import java.util.List;

import io.reactivex.Observable;
import io.reactivex.Single;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;
import io.reactivex.subjects.BehaviorSubject;
import io.reactivex.subjects.Subject;

/** Device-local selections from Edify Search, independent of account and library storage. */
public final class RecentSearchHistory extends SQLiteOpenHelper {
    static final String DATABASE = "edify_recent_search.db";
    static final int CAPACITY = 30;
    private static final String TABLE = "recent_search_selections";
    private static RecentSearchHistory instance;
    private final Subject<Boolean> changes = BehaviorSubject.createDefault(true).toSerialized();

    RecentSearchHistory(Context context) {
        super(context, DATABASE, null, 1);
    }

    public static synchronized RecentSearchHistory get(Context context) {
        if (instance == null) instance = new RecentSearchHistory(context.getApplicationContext());
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (video_id TEXT PRIMARY KEY NOT NULL, title TEXT, artist TEXT,"
                + " thumbnail TEXT, duration_ms INTEGER, selected_at INTEGER NOT NULL)");
    }

    void repairDuration(String id, long duration) {
        Single.fromCallable(() -> SavedDuration.fillMissing(getWritableDatabase(), TABLE, id, duration))
                .subscribeOn(Schedulers.single()).subscribe(changed -> {
                    if (changed > 0) changes.onNext(true);
                }, error -> android.util.Log.w("EdifySavedDuration", "Could not persist duration", error));
    }

    void repairArtwork(String id, String expected, String replacement) {
        Single.fromCallable(() -> SavedArtwork.replace(getWritableDatabase(), TABLE, id, expected, replacement))
                .subscribeOn(Schedulers.single()).subscribe(changed -> {
                    if (changed > 0) changes.onNext(true);
                }, error -> android.util.Log.w("EdifySavedArtwork", "Could not persist artwork reference"));
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unknown recent Search history version " + oldVersion);
    }

    static boolean accepts(Video video) {
        return VideoMenuPresenter.isLocalFavoriteCandidate(video) && !video.isBadgePlaylistInChannel();
    }

    public Single<Boolean> record(Video video) {
        if (!accepts(video)) return Single.just(false);
        String id = video.videoId;
        String title = video.getTitle();
        String artist = video.getAuthor();
        String thumbnail = SavedArtwork.forStorage(video);
        long duration = SavedDuration.forStorage(video);
        return Single.fromCallable(() -> {
            write(id, title, artist, thumbnail, duration, System.currentTimeMillis());
            changes.onNext(true);
            return true;
        }).subscribeOn(Schedulers.single()).observeOn(AndroidSchedulers.mainThread());
    }

    public Observable<List<Video>> observe(String untitled) {
        return changes.switchMapSingle(ignored -> Single.fromCallable(() -> read(untitled)).subscribeOn(Schedulers.single()))
                .observeOn(AndroidSchedulers.mainThread());
    }

    public Single<Integer> clear() {
        return Single.fromCallable(() -> {
            int count = deleteHistory();
            changes.onNext(true);
            return count;
        }).subscribeOn(Schedulers.single()).observeOn(AndroidSchedulers.mainThread());
    }

    void write(String id, String title, String artist, String thumbnail, long duration, long timestamp) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            // Preserve selection order when successive presses share the same clock tick.
            long latest = DatabaseUtils.longForQuery(db, "SELECT COALESCE(MAX(selected_at), 0) FROM " + TABLE, null);
            ContentValues values = new ContentValues();
            values.put("video_id", id);
            values.put("title", title);
            values.put("artist", artist);
            String existingArtwork = null;
            long existingDuration = -1;
            try (Cursor cursor = db.query(TABLE, new String[]{"thumbnail", "duration_ms"}, "video_id=?",
                    new String[]{id}, null, null, null)) {
                if (cursor.moveToFirst()) {
                    existingArtwork = cursor.getString(0);
                    existingDuration = cursor.getLong(1);
                }
            }
            values.put("thumbnail", existingArtwork == null ? thumbnail : existingArtwork);
            if (SavedDuration.isFinite(existingDuration)) duration = existingDuration;
            if (SavedDuration.isFinite(duration)) values.put("duration_ms", duration);
            values.put("selected_at", Math.max(timestamp, latest + 1));
            db.replaceOrThrow(TABLE, null, values);
            db.execSQL("DELETE FROM " + TABLE + " WHERE video_id IN (SELECT video_id FROM " + TABLE
                    + " ORDER BY selected_at DESC, video_id LIMIT -1 OFFSET " + CAPACITY + ")");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<Video> read(String untitled) {
        List<Video> videos = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(TABLE,
                new String[]{"video_id", "title", "artist", "thumbnail", "duration_ms"},
                null, null, null, null, "selected_at DESC, video_id")) {
            while (cursor.moveToNext()) {
                String title = cursor.getString(1);
                videos.add(Video.fromLocalFavorite(cursor.getString(0), LocalFavorites.present(title) == null ? untitled : title,
                        cursor.getString(2), cursor.getString(3), cursor.isNull(4) ? -1 : cursor.getLong(4)));
            }
        }
        return videos;
    }

    int deleteHistory() {
        return getWritableDatabase().delete(TABLE, null, null);
    }
}
