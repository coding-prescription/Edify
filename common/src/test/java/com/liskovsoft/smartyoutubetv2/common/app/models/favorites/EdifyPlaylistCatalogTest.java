package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalFavorites.SortOrder.*;
import static org.junit.Assert.*;

public class EdifyPlaylistCatalogTest {
    @Test public void localTimeSortKeepsStableIdsAndUsesCaseInsensitiveAlphabeticalOrder() {
        LocalPlaylists.Entry z = new LocalPlaylists.Entry(7, "Zed", 10, null);
        LocalPlaylists.Entry a = new LocalPlaylists.Entry(2, "ambient", 20, null);
        LocalPlaylists.Entry b = new LocalPlaylists.Entry(3, "Ambient", 20, null);
        List<LocalPlaylists.Entry> input = Arrays.asList(z, b, a);
        assertEquals(Arrays.asList(a, b, z), EdifyPlaylistCatalog.localOrder(input, ALPHABETICAL));
        assertEquals(Arrays.asList(a, b, z), EdifyPlaylistCatalog.localOrder(input, NEWEST));
        assertEquals(Arrays.asList(z, a, b), EdifyPlaylistCatalog.localOrder(input, OLDEST));
        assertEquals(Arrays.asList(z, b, a), input);
    }

    @Test public void accountDateFallbackUsesResponseOrderAndNeverChangesTheOriginalItem() {
        Video a = playlist("PL1", "Zed");
        Video b = playlist("PL2", "ambient");
        List<Video> service = Arrays.asList(a, b);
        assertEquals(service, EdifyPlaylistCatalog.accountOrder(service, NEWEST));
        assertEquals(Arrays.asList(b, a), EdifyPlaylistCatalog.accountOrder(service, OLDEST));
        assertEquals(Arrays.asList(b, a), EdifyPlaylistCatalog.accountOrder(service, ALPHABETICAL));
        assertEquals("PL1", EdifyPlaylistCatalog.accountIdentity(a));
        assertEquals("Zed", a.title);
    }

    @Test public void builtInCollectionsAreExcludedByIdRatherThanTitle() {
        assertTrue(EdifyPlaylistCatalog.isBuiltIn("LL"));
        assertTrue(EdifyPlaylistCatalog.isBuiltIn("VLLL"));
        assertTrue(EdifyPlaylistCatalog.isBuiltIn("LM"));
        assertTrue(EdifyPlaylistCatalog.isBuiltIn("VLLM"));
        assertTrue(EdifyPlaylistCatalog.isBuiltIn("FEmusic_liked_videos"));
        assertFalse(EdifyPlaylistCatalog.isBuiltIn(EdifyPlaylistCatalog.accountIdentity(playlist("PL987", "Liked Songs"))));
        assertTrue(EdifyPlaylistCatalog.isBuiltIn("WL"));
        assertTrue(EdifyPlaylistCatalog.isBuiltIn("VLWL"));
        assertFalse(EdifyPlaylistCatalog.isBuiltIn(EdifyPlaylistCatalog.accountIdentity(playlist("PL123", "Watch Later"))));
        assertFalse(EdifyPlaylistCatalog.isBuiltIn("Liked Videos"));
        assertFalse(EdifyPlaylistCatalog.isWatchLater("LL"));
    }

    private static Video playlist(String id, String title) {
        Video video = new Video();
        video.playlistId = id;
        video.title = title;
        return video;
    }
}
