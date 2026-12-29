package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.sqlite.SQLiteConstraintException;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, shadows = LocalFavoritesDatabaseTest.SQLiteDefaults.class)
public class LocalFavoritesDatabaseTest {
    private Context context;
    private LocalFavorites favorites;

    @Before
    public void open() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase("edify_local_likes.db");
        favorites = new LocalFavorites(context);
    }

    @After
    public void close() {
        favorites.close();
        context.deleteDatabase("edify_local_likes.db");
    }

    @Test
    public void menuAddIsIdempotentAndKeepsOriginalMetadataWithoutPlayback() {
        assertTrue(favorites.add("one", "Original", "Artist", "https://i.ytimg.com/vi/one/a.jpg", 61_000));
        assertFalse(favorites.add("one", "Duplicate", null, null, -1));
        assertTrue(favorites.contains("one"));
        assertEquals(1, favorites.songs("Untitled").size());
        assertEquals("Original", favorites.songs("Untitled").get(0).title);
        assertEquals(61_000, favorites.songs("Untitled").get(0).getDurationMs());
        LocalPlaybackQueue active = new LocalPlaybackQueue(favorites.songs("Untitled"));
        assertFalse(favorites.toggle("one", null, null, null, -1));
        assertTrue(favorites.add("two", "Next", "Artist", null, -1));
        assertNotNull(active.start("one"));
        assertNull(active.start("two"));
    }

    @Test
    public void savesWithoutAnAccountAndReopensTheSameLibrary() {
        Context edify = new ContextWrapper(context) {
            @Override public String getPackageName() { return "org.smarttube.beta"; }
        };
        assertTrue(LocalFavorites.isEnabled(edify));
        assertTrue(favorites.songs("Untitled").isEmpty());
        assertTrue(favorites.toggle("one", "Édify", "Original Artist", "https://i.ytimg.com/vi/one/a.jpg", 62_000));
        favorites.close();
        // A recreated store uses the same application database regardless of the caller's context wrapper.
        favorites = new LocalFavorites(edify);
        assertTrue(favorites.contains("one"));
        Video song = favorites.songs("Untitled").get(0);
        assertEquals("Édify", song.title);
        assertEquals("Original Artist", song.author);
        assertEquals("https://i.ytimg.com/vi/one/a.jpg", song.cardImageUrl);
        assertEquals(62_000, song.getDurationMs());
        assertFalse(favorites.toggle("one", null, null, null, -1));
        assertFalse(favorites.contains("one"));
        assertTrue(favorites.songs("Untitled").isEmpty());
    }

    @Test
    public void sortsWholeLibraryAndKeepsDifferentUploadsWithTheSameTitle() {
        favorites.toggle("z", "Zulu", null, null, -1);
        favorites.toggle("b", "Apple", null, null, -1);
        favorites.toggle("a", "Apple", null, null, -1);
        favorites.toggle("missing", "  ", "", "https://example.org/audio", 0);

        List<Video> songs = favorites.songs("Untitled");
        assertEquals(Arrays.asList("a", "b", "z", "missing"), songs.stream()
                .map(song -> song.videoId).collect(Collectors.toList()));
        Video missing = songs.get(3);
        assertEquals("Untitled", missing.title);
        assertNull(missing.author);
        assertNull(missing.cardImageUrl);
        assertEquals(-1, missing.getDurationMs());
    }

    @Test public void artworkRepairOnlyWritesIfTheStoredReferenceStillMatches() {
        favorites.add("id", "Title", null, null, -1);
        String first = "https://i.ytimg.com/vi/id/mqdefault.jpg";
        String second = "https://i.ytimg.com/vi/id/hqdefault.jpg";
        assertEquals(1, SavedArtwork.replace(favorites.getWritableDatabase(), "favorites", "id", null, first));
        assertEquals(0, SavedArtwork.replace(favorites.getWritableDatabase(), "favorites", "id", null, second));
        assertEquals(first, favorites.library("Untitled").songs(LocalFavorites.SortOrder.ALPHABETICAL).get(0).cardImageUrl);
    }

    @Test public void durationRepairPersistsAndRefreshesRuntimeWithoutOverwriting() {
        favorites.add("repair", "Repair", null, null, -1);
        favorites.add("known", "Known", null, null, 60_000);
        favorites.add("other", "Other", null, null, -1);

        assertEquals(0, SavedDuration.fillMissing(favorites.getWritableDatabase(), "favorites", "repair", -1));
        assertEquals(0, SavedDuration.fillMissing(favorites.getWritableDatabase(), "favorites", "repair", Long.MAX_VALUE));
        assertEquals(1, SavedDuration.fillMissing(favorites.getWritableDatabase(), "favorites", "repair", 90_000));
        assertEquals(0, SavedDuration.fillMissing(favorites.getWritableDatabase(), "favorites", "repair", 91_000));
        assertEquals(0, SavedDuration.fillMissing(favorites.getWritableDatabase(), "favorites", "known", 80_000));
        favorites.close();
        favorites = new LocalFavorites(context);
        LocalFavorites.Library library = favorites.library("Untitled");
        assertEquals(3, library.songCount());
        assertEquals(2, library.timedSongs());
        assertEquals(150_000, library.knownDurationMs());
        assertEquals(-1, library.songs(LocalFavorites.SortOrder.ALPHABETICAL).get(1).getDurationMs());
    }

    @Test
    public void collectionTotalsUseCommittedRowsAndOnlyKnownDurations() {
        assertEquals(0, favorites.library("Untitled").songCount());
        favorites.toggle("first", "First", null, null, 63_000);
        favorites.toggle("second", "Second", null, null, 79_500);
        favorites.toggle("unknown", "Unknown", null, null, -1);
        LocalFavorites.Library full = favorites.library("Untitled");
        assertEquals(3, full.songCount());
        assertEquals(2, full.timedSongs());
        assertEquals(142_500L, full.knownDurationMs());
        favorites.toggle("second", "Second", null, null, 79_500);
        LocalFavorites.Library reduced = favorites.library("Untitled");
        assertEquals(2, reduced.songCount());
        assertEquals(1, reduced.timedSongs());
        assertEquals(63_000L, reduced.knownDurationMs());
    }

    @Test(expected = SQLiteConstraintException.class)
    public void databaseRejectsDuplicateVideoId() {
        favorites.toggle("same", "First title", null, null, -1);
        favorites.getWritableDatabase().execSQL("INSERT INTO favorites(video_id, added_at) VALUES ('same', 0)");
    }

    @Test
    public void sortChoicePersistsAndBothOrdersAreDeterministic() {
        context.getSharedPreferences("edify_local_library", Context.MODE_PRIVATE).edit().clear().commit();
        assertEquals(LocalFavorites.SortOrder.ALPHABETICAL, LocalFavorites.SortOrder.read(context));
        favorites.getWritableDatabase().execSQL("INSERT INTO favorites(video_id,title,added_at) VALUES "
                + "('b','alpha',40),('a','ALPHA',30),('z','Zulu',40)");
        LocalFavorites.Library library = favorites.library("Untitled");
        assertEquals(Arrays.asList("a", "b", "z"), library.songs(LocalFavorites.SortOrder.ALPHABETICAL)
                .stream().map(song -> song.videoId).collect(Collectors.toList()));
        LocalFavorites.SortOrder.NEWEST.save(context);
        assertEquals(LocalFavorites.SortOrder.NEWEST, LocalFavorites.SortOrder.read(new ContextWrapper(context)));
        assertEquals(Arrays.asList("b", "z", "a"), library.songs(LocalFavorites.SortOrder.NEWEST)
                .stream().map(song -> song.videoId).collect(Collectors.toList()));
        LocalFavorites.SortOrder.OLDEST.save(context);
        assertEquals(LocalFavorites.SortOrder.OLDEST, LocalFavorites.SortOrder.read(new ContextWrapper(context)));
        assertEquals(Arrays.asList("a", "b", "z"), library.songs(LocalFavorites.SortOrder.OLDEST)
                .stream().map(song -> song.videoId).collect(Collectors.toList()));
        context.getSharedPreferences("edify_local_library", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test public void customOrderIsIndependentOfMembershipMetadataAndAutomaticSorts() {
        context.getSharedPreferences("edify_local_library", Context.MODE_PRIVATE).edit().clear().commit();
        try {
            favorites.add("a", "A", null, null, 20000);
            favorites.add("b", "B", null, null, 30000);
            favorites.add("c", "C", null, null, 40000);
            LocalFavorites.saveCustomOrder(context, Arrays.asList("c", "a", "b"));
            favorites.close();
            favorites = new LocalFavorites(new ContextWrapper(context));
            assertTrue(LocalFavorites.usesCustomOrder(context));
            assertEquals(Arrays.asList("c", "a", "b"), displayIds());
            assertEquals(90000L, favorites.library("Untitled").knownDurationMs());
            favorites.toggle("a", "A", null, null, 20000);
            favorites.add("d", "D", null, null, 50000);
            assertEquals(Arrays.asList("c", "b", "d"), displayIds());
            LocalFavorites.SortOrder.ALPHABETICAL.save(context);
            assertFalse(LocalFavorites.usesCustomOrder(context));
            assertTrue(LocalFavorites.hasCustomOrder(context));
            assertEquals(Arrays.asList("b", "c", "d"), displayIds());
            LocalFavorites.saveCustomOrder(context, null);
            assertEquals(Arrays.asList("c", "b", "d"), displayIds());
            LocalFavorites.saveCustomOrder(context, Arrays.asList("d", "d", "removed", "b"));
            assertEquals(Arrays.asList("d", "b", "c"), displayIds());
        } finally {
            context.getSharedPreferences("edify_local_library", Context.MODE_PRIVATE).edit().clear().commit();
        }
    }

    private List<String> displayIds() {
        return LocalFavorites.displaySongs(context, favorites.library("Untitled"))
                .stream().map(song -> song.videoId).collect(Collectors.toList());
    }

    // Legacy Robolectric may not load framework resources on the first DB open.
    // Supply SQLite settings while exercising the actual schema and operations.
    @Implements(className = "android.database.sqlite.SQLiteGlobal", isInAndroidSdk = false)
    public static class SQLiteDefaults {
        @Implementation public static String getDefaultJournalMode() { return "DELETE"; }
        @Implementation public static String getDefaultSyncMode() { return "FULL"; }
        @Implementation public static int getJournalSizeLimit() { return 524288; }
        @Implementation public static int getIdleConnectionTimeout() { return 30000; }
        @Implementation public static int getWALAutoCheckpoint() { return 100; }
        @Implementation public static int getWALConnectionPoolSize() { return 4; }
        @Implementation public static String getWALSyncMode() { return "NORMAL"; }
    }
}
