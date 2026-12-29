package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;

import static org.junit.Assert.*;

public class EdifyLikesCollectionQueueTest {
    @Test public void playStartsFirstDisplayedTrackAndKeepsACompleteSnapshot() {
        ArrayList<Video> shown = new ArrayList<>(Arrays.asList(song("z"), song("a"), song("b")));
        Video start = BrowsePresenter.localLikesStart(shown, false, new Random(1));
        Collections.reverse(shown);
        LocalPlaybackQueue queue = start.takeLocalQueueStart();
        assertEquals("z", start.videoId);
        assertEquals(3, queue.size());
        assertEquals("a", queue.idAt(1));
        assertFalse(queue.shouldShuffleOnStart());
        assertEquals(0, queue.positionOf(start));
    }

    @Test public void shuffleStartsInsideTrustedSnapshotAndDelegatesShuffleToPlayback() {
        Random chooseLast = new Random() {
            @Override public int nextInt(int bound) { return bound - 1; }
        };
        Video start = BrowsePresenter.localLikesStart(Arrays.asList(song("z"), song("a")), true, chooseLast);
        LocalPlaybackQueue queue = start.takeLocalQueueStart();
        assertEquals("a", start.videoId);
        assertEquals(2, queue.size());
        assertEquals(1, queue.positionOf(start));
        assertTrue(queue.shouldShuffleOnStart());
        assertNull(BrowsePresenter.localLikesStart(Collections.emptyList(), true, chooseLast));
    }

    private static Video song(String id) {
        return Video.fromLocalFavorite(id, id, null, null, -1);
    }
}
