package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, shadows = LocalFavoritesDatabaseTest.SQLiteDefaults.class)
public class RecentSearchHistoryTest {
    private Context context;
    private RecentSearchHistory history;

    @Before public void open() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(RecentSearchHistory.DATABASE);
        history = new RecentSearchHistory(context);
    }

    @After public void close() {
        history.close();
        context.deleteDatabase(RecentSearchHistory.DATABASE);
    }

    @Test public void selectionUpdatesRecencyAndMetadataAcrossDatabaseReopening() {
        history.write("a", "First", null, null, -1, 100);
        history.write("b", null, null, null, -1, 100);
        history.write("a", "Updated", "Artist", "https://i.ytimg.com/vi/a/default.jpg", 72000, 100);
        history.close();
        history = new RecentSearchHistory(context);
        List<Video> recent = history.read("Untitled");
        assertEquals(2, recent.size());
        assertEquals("a", recent.get(0).videoId);
        assertEquals("Updated", recent.get(0).title);
        assertEquals("Artist", recent.get(0).author);
        assertEquals(72000, recent.get(0).getDurationMs());
        assertEquals("Untitled", recent.get(1).title);
    }

    @Test public void historyCapsAtThirtyAndClearLeavesFavoritesAndPlaylists() {
        try (LocalFavorites favorites = new LocalFavorites(context);
             LocalPlaylists playlists = new LocalPlaylists(context)) {
            long id = playlists.createEntry("Work");
            playlists.insertTrack(id, "video-30", "Song", null, null, -1);
            favorites.add("video-30", "Song", null, null, -1);
            for (int i = 0; i < 32; i++) history.write("video-" + i, "Song", null, null, -1, 100);
            List<Video> recent = history.read("Untitled");
            assertEquals(30, recent.size());
            assertEquals("video-31", recent.get(0).videoId);
            assertEquals("video-2", recent.get(29).videoId);
            assertEquals(30, history.deleteHistory());
            assertTrue(history.read("Untitled").isEmpty());
            assertTrue(favorites.contains("video-30"));
            assertEquals("video-30", playlists.tracks(id, "Untitled").get(0).videoId);
            playlists.deleteEntry(id);
            favorites.toggle("video-30", null, null, null, -1);
        }
    }

    @Test public void onlyPlayableVideosAreEligible() {
        Video item = new Video();
        assertFalse(RecentSearchHistory.accepts(item));
        item.videoId = "id";
        item.itemType = MediaItem.TYPE_CHANNEL;
        assertFalse(RecentSearchHistory.accepts(item));
        item.itemType = MediaItem.TYPE_PLAYLIST;
        assertFalse(RecentSearchHistory.accepts(item));
        item.itemType = MediaItem.TYPE_VIDEO;
        item.isUnplayable = true;
        assertFalse(RecentSearchHistory.accepts(item));
        item.isUnplayable = false;
        assertTrue(RecentSearchHistory.accepts(item));
    }
}
