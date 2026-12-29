package com.liskovsoft.smartyoutubetv2.common.app.models.favorites;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class SavedArtworkTest {
    private static final String ID = "aqBCd12FghI";

    @Test public void storedArtworkIsFirstAndFallbacksStayOnTheSameVideo() {
        String stored = "https://i.ytimg.com/vi/" + ID + "/maxresdefault.jpg";
        String recent = "https://i.ytimg.com/vi/" + ID + "/mqdefault.jpg";
        assertEquals(Arrays.asList(stored, recent, "https://i.ytimg.com/vi/" + ID + "/hqdefault.jpg"),
                SavedArtwork.candidates(ID, stored + "?token=discard", recent));
        assertEquals(Arrays.asList(recent, "https://i.ytimg.com/vi/" + ID + "/hqdefault.jpg"),
                SavedArtwork.candidates(ID, "https://example.com/image", null));
        assertTrue(SavedArtwork.candidates("bad/path", null, null).isEmpty());
    }
}
