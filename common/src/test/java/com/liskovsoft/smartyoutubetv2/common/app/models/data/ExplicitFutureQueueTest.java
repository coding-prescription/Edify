package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE)
public class ExplicitFutureQueueTest {
    private Playlist playlist;

    @Before public void setUp() {
        playlist = Playlist.instance();
        playlist.clear();
    }

    @After public void tearDown() {
        playlist.clear();
    }

    @Test public void removesOnlyASeparateExplicitFutureOccurrence() {
        Video current = Video.from("abcdefghijk");
        Video differentPlaylistOccurrence = Video.from("abcdefghijk");
        differentPlaylistOccurrence.playlistId = "playlist";
        differentPlaylistOccurrence.explicitlyQueued = true;
        Video unrelated = Video.from("lmnopqrstuv");
        playlist.addAll(java.util.Arrays.asList(current, differentPlaylistOccurrence, unrelated));
        playlist.setCurrent(current);

        assertTrue(playlist.containsExplicitFuture(current));
        assertTrue(playlist.removeExplicitFuture(current));
        assertFalse(playlist.containsExplicitFuture(current));
        assertSame(current, playlist.getCurrent());
        assertSame(unrelated, playlist.getNext());
    }

    @Test public void leavesCurrentAndNonExplicitFutureEntriesInPlace() {
        Video current = Video.from("abcdefghijk");
        current.explicitlyQueued = true;
        Video differentPlaylistOccurrence = Video.from("abcdefghijk");
        differentPlaylistOccurrence.playlistId = "playlist";
        playlist.addAll(java.util.Arrays.asList(current, differentPlaylistOccurrence));
        playlist.setCurrent(current);

        assertFalse(playlist.removeExplicitFuture(current));
        assertSame(current, playlist.getCurrent());
        assertSame(differentPlaylistOccurrence, playlist.getNext());
    }
}
