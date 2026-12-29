package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants.*;
import static org.junit.Assert.*;

public class LocalFinitePlaybackQueueTest {
    @Test
    public void selectingAnyPositionUsesTheDisplayedOrderAndIsolatedIdentity() {
        Video a = song("a", "A");
        Video b = song("b", "Same title");
        Video c = song("c", "Same title");
        for (List<Video> order : Arrays.asList(Arrays.asList(a, b, c), Arrays.asList(c, b, a))) {
            LocalPlaybackQueue source = new LocalPlaybackQueue(order);
            Video middle = source.start("b");
            assertSame(source, middle.takeLocalQueueStart());
            assertNull(middle.takeLocalQueueStart());
            assertNull(middle.getPlaylistId());
            FinitePlaybackQueue queue = new FinitePlaybackQueue(source);
            assertEquals(1, queue.indexOf(middle));
            assertEquals(order.get(0).videoId, queue.adjacent(middle, true, false, false).videoId);
            assertEquals(order.get(2).videoId, queue.adjacent(middle, false, false, false).videoId);
            assertEquals(-1, queue.indexOf(b));
            assertEquals(-1, queue.indexOf(new LocalPlaybackQueue(order).start("b")));
        }
    }

    @Test
    public void shuffleCycleContainsEverySongOnceAndWrapsOnlyForRepeatAll() {
        LocalPlaybackQueue source = new LocalPlaybackQueue(Arrays.asList(song("a", "A"),
                song("b", "B"), song("c", "C"), song("b", "Duplicate ID")));
        FinitePlaybackQueue queue = new FinitePlaybackQueue(source);
        Video start = source.start("b");
        queue.startShuffle(start, new Random(42));
        Set<String> played = new HashSet<>();
        Video current = start;
        for (int i = 0; i < 3; i++) {
            assertTrue(played.add(current.videoId));
            Video next = queue.adjacent(current, false, true, false);
            if (i < 2) {
                assertEquals(current.videoId, queue.adjacent(next, true, true, false).videoId);
                current = next;
            } else {
                assertNull(next);
            }
        }
        assertEquals(new HashSet<>(Arrays.asList("a", "b", "c")), played);
        assertEquals(start.videoId, queue.adjacent(current, false, true, true).videoId);
    }

    @Test
    public void explicitLocalPlaylistShuffleIsRetainedOnTheTrustedStart() {
        List<Video> songs = Arrays.asList(song("a", "A"), song("b", "B"));
        LocalPlaybackQueue shuffled = new LocalPlaybackQueue(songs, true);
        LocalPlaybackQueue fromStart = shuffled.start("b").takeLocalQueueStart();
        assertSame(shuffled, fromStart);
        assertTrue(fromStart.shouldShuffleOnStart());
        assertFalse(new LocalPlaybackQueue(songs).shouldShuffleOnStart());
    }

    @Test
    public void changesToLibraryDoNotChangeTheActiveSnapshot() {
        List<Video> rows = new ArrayList<>(Arrays.asList(song("a", "A"), song("b", "B")));
        LocalPlaybackQueue source = new LocalPlaybackQueue(rows);
        rows.get(1).title = "Overwritten";
        rows.remove(1);
        rows.add(song("c", "C"));
        FinitePlaybackQueue queue = new FinitePlaybackQueue(source);
        Video next = queue.adjacent(source.start("a"), false, false, false);
        assertEquals("b", next.videoId);
        assertEquals("B", next.title);
        assertNull(queue.adjacent(next, false, false, false));
        assertEquals("a", queue.adjacent(next, false, false, true).videoId);
        assertNull(source.start("c"));
    }

    @Test
    public void emptyAndSingleSongModesAndRepeatTransitions() {
        LocalPlaybackQueue empty = new LocalPlaybackQueue(Collections.emptyList());
        assertNull(empty.start("missing"));
        LocalPlaybackQueue single = new LocalPlaybackQueue(Collections.singletonList(song("a", "A")));
        FinitePlaybackQueue queue = new FinitePlaybackQueue(single);
        Video video = single.start("a");
        assertFalse(queue.canShuffle());
        assertTrue(queue.containsCurrent(video, null));
        assertNull(queue.adjacent(video, false, false, false));
        assertEquals("a", queue.adjacent(video, false, false, true).videoId);
        assertEquals(PLAYBACK_MODE_LIST, VideoLoaderController.localPlaybackMode(PLAYBACK_MODE_PAUSE));
        assertEquals(PLAYBACK_MODE_ONE, VideoLoaderController.localPlaybackMode(PLAYBACK_MODE_ONE));
        assertEquals(VideoLoaderController.QUEUE_REPEAT_ONE, VideoLoaderController.sessionRepeatMode(PLAYBACK_MODE_ONE, true));
        assertEquals(PLAYBACK_MODE_ALL, VideoLoaderController.nextSessionPlaybackMode(PLAYBACK_MODE_LIST, true));
        assertEquals(PLAYBACK_MODE_ONE, VideoLoaderController.nextSessionPlaybackMode(PLAYBACK_MODE_ALL, true));
        assertEquals(PLAYBACK_MODE_LIST, VideoLoaderController.nextSessionPlaybackMode(PLAYBACK_MODE_ONE, true));
    }

    private static Video song(String id, String title) {
        return Video.fromLocalFavorite(id, title, null, null, -1);
    }
}
