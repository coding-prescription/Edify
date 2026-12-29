package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EdifyVinylPlayerTest {
    @Test public void playabilityStatusCannotReplaceTheOriginalSongTitle() {
        assertEquals("Song title", EdifyVinylPlayer.musicTitle("Song title", "OK"));
        assertEquals("OK", EdifyVinylPlayer.musicTitle("OK", "OK"));
        assertEquals("Updated title", EdifyVinylPlayer.musicTitle("Song title", "Updated title"));
    }

    @Test public void straightTrackUsesAClampedLinearPosition() {
        assertEquals(0f, EdifyVinylPlayer.trackFraction(150, -1), 0f);
        assertEquals(0f, EdifyVinylPlayer.trackFraction(-1, 300), 0f);
        assertEquals(.25f, EdifyVinylPlayer.trackFraction(75, 300), 0f);
        assertEquals(.5f, EdifyVinylPlayer.trackFraction(150, 300), 0f);
        assertEquals(1f, EdifyVinylPlayer.trackFraction(900, 300), 0f);
    }

    @Test public void timestampsHandleTrackAndLongFormDurations() {
        assertEquals("0:00", EdifyVinylPlayer.timestamp(-1));
        assertEquals("0:00", EdifyVinylPlayer.timestamp(999));
        assertEquals("3:05", EdifyVinylPlayer.timestamp(185000));
        assertEquals("59:59", EdifyVinylPlayer.timestamp(3599999));
        assertEquals("1:02:03", EdifyVinylPlayer.timestamp(3723000));
    }
}
