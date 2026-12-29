package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class PlaybackArtworkTest {
    @Test
    public void keepsCurrentImageAndRequestAcrossRecovery() {
        PlaybackArtwork<Object> artwork = new PlaybackArtwork<>();
        Object bitmap = new Object();
        assertTrue(artwork.select("a", "url-a"));
        PlaybackArtwork.Request pending = artwork.request();

        assertFalse(artwork.select("a", "url-a"));
        assertSame(pending, artwork.request());
        artwork.complete(pending, bitmap);

        assertFalse(artwork.select("a", "url-a"));
        assertSame(bitmap, artwork.get("a", "url-a"));
    }

    @Test
    public void rejectsLateArtworkEvenWhenReturningToTheSameTrack() {
        PlaybackArtwork<Object> artwork = new PlaybackArtwork<>();
        Object bitmap = new Object();
        artwork.select("a", "url-a");
        PlaybackArtwork.Request oldA = artwork.request();
        artwork.complete(oldA, bitmap);

        artwork.select("b", "url-b");
        assertNull(artwork.get("a", "url-a"));
        PlaybackArtwork.Request oldB = artwork.request();
        artwork.select("a", "url-a");
        artwork.complete(oldA, bitmap);
        artwork.complete(oldB, bitmap);
        assertNull(artwork.get("a", "url-a"));

        artwork.complete(artwork.request(), bitmap);
        assertSame(bitmap, artwork.get("a", "url-a"));
    }

    @Test
    public void replacesChangedUrlAndClearsBeforeSessionTeardown() {
        PlaybackArtwork<Object> artwork = new PlaybackArtwork<>();
        artwork.select("a", "old-url");
        PlaybackArtwork.Request first = artwork.request();

        assertTrue(artwork.select("a", "new-url"));
        artwork.complete(first, new Object());
        assertNull(artwork.get("a", "new-url"));

        PlaybackArtwork.Request second = artwork.request();
        artwork.select(null, null);
        assertNull(artwork.request());
        artwork.complete(second, new Object());
        assertNull(artwork.get("a", "new-url"));
    }
}
