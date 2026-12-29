package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class TikTokInbox extends SQLiteOpenHelper {
    interface Result {
        void loaded(List<Entry> entries);
    }

    static final class Entry {
        final String id;
        final String creator;
        final long added;
        final String caption;
        final String author;
        final String thumbnail;

        Entry(String id, String creator, long added, String caption, String author, String thumbnail) {
            this.id = id;
            this.creator = creator;
            this.added = added;
            this.caption = caption;
            this.author = author;
            this.thumbnail = thumbnail;
        }

        String title() {
            return caption == null ? "TikTok by @" + creator : caption;
        }

        String attribution() {
            return author == null ? "@" + creator : author + " · @" + creator;
        }
    }

    private static TikTokInbox instance;
    private final ExecutorService queries = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Runnable> listeners = new LinkedHashSet<>();

    static synchronized TikTokInbox get(Context context) {
        if (instance == null) instance = new TikTokInbox(context.getApplicationContext());
        return instance;
    }

    TikTokInbox(Context context) {
        super(context, "edify_tiktoks.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE posts (id TEXT PRIMARY KEY NOT NULL, creator TEXT NOT NULL,"
                + " url TEXT NOT NULL, added INTEGER NOT NULL, caption TEXT, author TEXT, thumbnail TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int before, int after) {
        throw new IllegalStateException("Unexpected inbox schema upgrade");
    }

    boolean add(TikTokLinks.Post post) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("id", post.id);
        values.put("creator", post.creator);
        values.put("url", post.url);
        values.put("added", System.currentTimeMillis());
        boolean added;
        db.beginTransaction();
        try {
            added = db.insertWithOnConflict("posts", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1;
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        if (added) changed();
        return added;
    }

    void updateMetadata(String id, String caption, String author, String thumbnail) {
        if (caption == null && author == null && thumbnail == null) return;
        ContentValues values = new ContentValues();
        values.put("caption", caption);
        values.put("author", author);
        values.put("thumbnail", thumbnail);
        if (getWritableDatabase().update("posts", values, "id = ?", new String[] {id}) > 0) changed();
    }

    void load(Result result) {
        queries.execute(() -> {
            List<Entry> entries = new ArrayList<>();
            try (Cursor rows = getReadableDatabase().query("posts", new String[] {"id", "creator", "added", "caption", "author", "thumbnail"},
                    null, null, null, null, "added DESC, rowid DESC")) {
                while (rows.moveToNext()) {
                    entries.add(new Entry(rows.getString(0), rows.getString(1), rows.getLong(2),
                            rows.getString(3), rows.getString(4), rows.getString(5)));
                }
                main.post(() -> result.loaded(entries));
            } catch (RuntimeException error) {
                main.post(() -> result.loaded(null));
            }
        });
    }

    void remove(String id, Runnable failed) {
        queries.execute(() -> {
            try {
                getWritableDatabase().delete("posts", "id = ?", new String[] {id});
                changed();
            } catch (RuntimeException error) {
                main.post(failed);
            }
        });
    }

    void observe(Runnable listener) {
        listeners.add(listener);
    }

    void unobserve(Runnable listener) {
        listeners.remove(listener);
    }

    private void changed() {
        main.post(() -> {
            for (Runnable listener : new ArrayList<>(listeners)) listener.run();
        });
    }
}
