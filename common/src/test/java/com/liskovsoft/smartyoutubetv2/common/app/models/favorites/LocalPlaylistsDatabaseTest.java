package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, shadows = LocalFavoritesDatabaseTest.SQLiteDefaults.class)
public class LocalPlaylistsDatabaseTest {
    private Context context;
    private LocalPlaylists playlists;
    private LocalFavorites favorites;

    @Before public void open() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase("edify_local_playlists.db");
        context.deleteDatabase("edify_local_likes.db");
        playlists = new LocalPlaylists(context);
        favorites = new LocalFavorites(context);
    }

    @After public void close() {
        playlists.close();
        favorites.close();
        context.deleteDatabase("edify_local_playlists.db");
        context.deleteDatabase("edify_local_likes.db");
    }

    @Test public void galleryCountsCommittedMembershipAndRepairDoesNotAddTracks() {
        long first = playlists.createEntry("First");
        long second = playlists.createEntry("Second");
        assertEquals(0, playlists.list().get(0).trackCount);
        assertTrue(playlists.insertTrack(first, "shared", "Song", null, null, -1));
        assertTrue(playlists.insertTrack(second, "shared", "Song", null, null, -1));
        assertEquals(2, SavedDuration.fillMissing(playlists.getWritableDatabase(), "tracks", "shared", 61_000));
        assertEquals(0, SavedDuration.fillMissing(playlists.getWritableDatabase(), "tracks", "shared", 62_000));
        assertEquals(1, playlists.list().get(0).trackCount);
        assertEquals(1, playlists.list().get(1).trackCount);
        assertEquals(61_000, playlists.tracks(first, "Untitled").get(0).getDurationMs());
        assertTrue(playlists.removeTrack(first, "shared"));
        assertEquals(0, playlists.list().get(0).trackCount);
        assertEquals(1, playlists.list().get(1).trackCount);
    }

    @Test public void creationRenameTracksAndOrderPersistAcrossReopening() {
        long id = playlists.createEntry(" Evenings ");
        assertEquals("Evenings", playlists.list().get(0).name);
        assertTrue(playlists.list().get(0).createdAt > 0);
        assertTrue(playlists.renameEntry(id, "Late Night"));
        assertTrue(add(id, "z"));
        assertTrue(add(id, "a"));
        assertFalse(add(id, "z"));
        playlists.close();
        playlists = new LocalPlaylists(context);
        assertEquals(id, playlists.list().get(0).id);
        assertEquals("Late Night", playlists.list().get(0).name);
        assertEquals(Arrays.asList("z", "a"), ids(id));
        assertEquals(61_000, playlists.tracks(id, "Untitled").get(0).getDurationMs());
        assertTrue(playlists.removeTrack(id, "z"));
        assertTrue(add(id, "z"));
        assertEquals(Arrays.asList("a", "z"), ids(id));
    }

    @Test public void playlistsAndFavoritesAreIndependentAndSnapshotsSurviveEdits() {
        assertTrue(favorites.toggle("one", "Song", null, null, -1));
        long first = playlists.createEntry("First");
        long second = playlists.createEntry("Second");
        assertTrue(favorites.contains("one"));
        assertTrue(add(first, "one"));
        assertTrue(add(second, "one"));
        assertTrue(add(second, "two"));
        LocalPlaybackQueue snapshot = new LocalPlaybackQueue(playlists.tracks(second, "Untitled"));
        assertTrue(playlists.deleteEntry(first));
        assertTrue(playlists.tracks(first, "Untitled").isEmpty());
        assertTrue(favorites.contains("one"));
        assertFalse(favorites.toggle("one", null, null, null, -1));
        assertEquals(Arrays.asList("one", "two"), ids(second));
        assertTrue(playlists.removeTrack(second, "one"));
        assertNotNull(snapshot.start("one"));
        assertEquals("two", snapshot.idAt(1));
    }

    @Test public void modePersistenceSeparatesLocalAndAccountLoading() {
        assertFalse(LocalPlaylists.Mode.fromPreference(null).showLocal());
        assertTrue(LocalPlaylists.Mode.LOCAL.showLocal());
        assertFalse(LocalPlaylists.Mode.LOCAL.loadAccountInLocalScreen(true));
        assertTrue(LocalPlaylists.Mode.MERGE.showLocal());
        assertTrue(LocalPlaylists.Mode.MERGE.loadAccountInLocalScreen(true));
        assertFalse(LocalPlaylists.Mode.MERGE.loadAccountInLocalScreen(false));
        for (LocalPlaylists.Mode mode : LocalPlaylists.Mode.values()) {
            mode.save(context);
            assertEquals(mode, LocalPlaylists.Mode.read(context));
        }
    }

    @Test public void coverFollowsFirstAvailableTrackAndSortPreferenceIsIndependent() {
        long id = playlists.createEntry("Covers");
        assertNull(playlists.list().get(0).cover);
        assertTrue(playlists.insertTrack(id, "empty", "No image", null, null, -1));
        assertTrue(playlists.insertTrack(id, "first", "First", null, "https://i.ytimg.com/vi/first/a.jpg", -1));
        assertTrue(playlists.insertTrack(id, "second", "Second", null, "https://i.ytimg.com/vi/second/a.jpg", -1));
        assertEquals("https://i.ytimg.com/vi/first/a.jpg", playlists.list().get(0).cover);
        assertTrue(playlists.removeTrack(id, "first"));
        assertEquals("https://i.ytimg.com/vi/second/a.jpg", playlists.list().get(0).cover);
        LocalFavorites.SortOrder.OLDEST.save(context);
        LocalPlaylists.saveSort(context, LocalFavorites.SortOrder.NEWEST);
        assertEquals(LocalFavorites.SortOrder.NEWEST, LocalPlaylists.readSort(context));
        assertEquals(LocalFavorites.SortOrder.OLDEST, LocalFavorites.SortOrder.read(context));
    }

    @Test public void trackSortIsPerPlaylistAndDoesNotChangeInsertionOrActiveSnapshot() {
        long id = playlists.createEntry("Sorted");
        long other = playlists.createEntry("Separate");
        playlists.insertTrack(id, "z", "Zulu", null, null, -1);
        playlists.insertTrack(id, "a", "alpha", null, null, -1);
        playlists.insertTrack(id, "tie", "ALPHA", null, null, -1);
        playlists.getWritableDatabase().execSQL("UPDATE tracks SET added_at=1 WHERE video_id='z'");
        playlists.getWritableDatabase().execSQL("UPDATE tracks SET added_at=2 WHERE video_id!='z'");
        LocalFavorites.Library library = playlists.sortedTracks(id, "Untitled");
        LocalPlaybackQueue alphabetical = new LocalPlaybackQueue(library.songs(LocalFavorites.SortOrder.ALPHABETICAL));
        LocalPlaybackQueue newest = new LocalPlaybackQueue(library.songs(LocalFavorites.SortOrder.NEWEST));
        LocalPlaybackQueue oldest = new LocalPlaybackQueue(library.songs(LocalFavorites.SortOrder.OLDEST));
        assertEquals("a", alphabetical.idAt(0));
        assertEquals("tie", alphabetical.idAt(1));
        assertEquals("a", newest.idAt(0));
        assertEquals("z", newest.idAt(2));
        assertEquals("z", oldest.idAt(0));

        LocalPlaylists.saveTrackSort(context, id, LocalFavorites.SortOrder.NEWEST);
        playlists.close();
        playlists = new LocalPlaylists(context);
        assertEquals(LocalFavorites.SortOrder.NEWEST, LocalPlaylists.readTrackSort(context, id));
        assertEquals(LocalFavorites.SortOrder.ALPHABETICAL, LocalPlaylists.readTrackSort(context, other));
        assertEquals(Arrays.asList("z", "a", "tie"), ids(id));
        playlists.removeTrack(id, "a");
        assertEquals("a", alphabetical.idAt(0));
    }

    private boolean add(long id, String videoId) {
        return playlists.insertTrack(id, videoId, "Song " + videoId, "Artist", "https://i.ytimg.com/vi/one/a.jpg", 61_000);
    }

    private List<String> ids(long id) {
        return playlists.tracks(id, "Untitled").stream().map(v -> v.videoId).collect(Collectors.toList());
    }
}
