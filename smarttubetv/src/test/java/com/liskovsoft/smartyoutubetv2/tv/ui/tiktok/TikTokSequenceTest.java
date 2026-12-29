package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class TikTokSequenceTest {
    @Test
    public void finiteOrderAndRepeat() {
        TikTokSequence<String> queue = new TikTokSequence<>();
        queue.setSource(Arrays.asList("newest", "middle", "oldest"), null);
        assertNull(queue.adjacent("newest", -1, false));
        assertEquals("middle", queue.adjacent("newest", 1, true));
        assertNull(queue.adjacent("oldest", 1, true));
        queue.cycleRepeat();
        assertEquals("newest", queue.adjacent("oldest", 1, true));
        assertEquals("oldest", queue.adjacent("newest", -1, false));
        queue.cycleRepeat();
        assertEquals("middle", queue.adjacent("middle", 1, true));
        assertEquals("oldest", queue.adjacent("middle", 1, false));
        queue.cycleRepeat();
        assertNull(queue.adjacent("oldest", 1, true));
    }

    @Test
    public void shuffleStaysStableAsSharesArriveAndRemovalsCommit() {
        TikTokSequence<String> queue = new TikTokSequence<>();
        queue.setSource(Arrays.asList("a", "b", "c"), "b");
        queue.toggleShuffle("b");
        String first = queue.adjacent("b", 1, false);
        String second = queue.adjacent(first, 1, false);
        Set<String> visits = new HashSet<>(Arrays.asList("b", first, second));
        assertEquals(new HashSet<>(Arrays.asList("a", "b", "c")), visits);
        queue.setSource(Arrays.asList("d", "a", "b", "c"), "b");
        assertEquals(first, queue.adjacent("b", 1, false));
        assertEquals(second, queue.adjacent(first, 1, false));
        assertEquals("d", queue.adjacent(second, 1, false));
        queue.setSource(Arrays.asList("d", "b", second), "b");
        assertEquals(second, queue.adjacent("b", 1, false));
        queue.toggleShuffle("b");
        assertEquals("d", queue.adjacent("b", -1, false));
    }
}
