package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import org.junit.Test;

import static org.junit.Assert.*;

public class LocalFavoriteMetadataTest {
    @Test
    public void thumbnailKeepsOnlyARecognizedHttpsImageReference() {
        assertEquals("https://i.ytimg.com/vi/id/hqdefault.jpg",
                LocalFavorites.safeThumbnail("https://i.ytimg.com/vi/id/hqdefault.jpg?extra=x#fragment"));
        assertNull(LocalFavorites.safeThumbnail("https://r1.googlevideo.com/videoplayback?x=y"));
        assertNull(LocalFavorites.safeThumbnail("https://secret@i.ytimg.com/vi/id/hqdefault.jpg"));
        assertNull(LocalFavorites.safeThumbnail("not a URL"));
    }

    @Test
    public void reconstructsReplayableVideoWithoutRemoteQueueIdentity() {
        Video song = Video.fromLocalFavorite("id", "OK", null, null, 3_661_000);
        assertEquals("id", song.videoId);
        assertEquals("OK", song.title);
        assertEquals("1:01:01", song.badge);
        assertNull(song.author);
        assertNull(song.playlistId);
        assertNull(LocalFavorites.present("  "));
    }

    @Test
    public void sortPreferenceKeepsExistingValuesAndDefaultsSafely() {
        assertEquals(LocalFavorites.SortOrder.ALPHABETICAL, LocalFavorites.SortOrder.fromPreference(null));
        assertEquals(LocalFavorites.SortOrder.ALPHABETICAL, LocalFavorites.SortOrder.fromPreference("ALPHABETICAL"));
        assertEquals(LocalFavorites.SortOrder.NEWEST, LocalFavorites.SortOrder.fromPreference("NEWEST"));
        assertEquals(LocalFavorites.SortOrder.OLDEST, LocalFavorites.SortOrder.fromPreference("OLDEST"));
        assertEquals(LocalFavorites.SortOrder.ALPHABETICAL, LocalFavorites.SortOrder.fromPreference("unknown"));
    }
}
