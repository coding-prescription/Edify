package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class PlaybackDismissalTest {
    @Test
    public void explicitStopSilencesBeforeTeardownAndFinishesOnce() {
        PlaybackDismissal dismissal = new PlaybackDismissal();
        List<String> calls = new ArrayList<>();
        assertTrue(dismissal.dismiss(() -> {
            assertTrue(dismissal.isRequested());
            calls.add("silence");
        }, () -> calls.add("release"), () -> calls.add("finish")));
        assertFalse(dismissal.dismiss(() -> fail("duplicate stop"), () -> fail("duplicate release"),
                () -> fail("duplicate finish")));
        assertEquals(Arrays.asList("silence", "release", "finish"), calls);
    }

    @Test
    public void dismissedFragmentCannotRestartWhileReleaseCancelsPendingWork() {
        PlaybackDismissal dismissal = new PlaybackDismissal();
        List<Runnable> pending = new ArrayList<>();
        pending.add(() -> fail("scheduled recovery"));
        pending.add(() -> fail("automatic queue advancement"));

        dismissal.dismiss(() -> assertTrue(dismissal.isRequested()), pending::clear, () -> {
            assertTrue(pending.isEmpty());
            assertTrue(dismissal.isRequested());
        });
    }

    @Test
    public void aNewPlaybackFragmentStartsNormallyAfterDismissal() {
        PlaybackDismissal previous = new PlaybackDismissal();
        previous.dismiss(() -> {}, () -> {}, () -> {});
        PlaybackDismissal reopened = new PlaybackDismissal();
        assertTrue(previous.isRequested());
        assertFalse(reopened.isRequested());
        assertTrue(reopened.dismiss(() -> {}, () -> {}, () -> {}));
    }
}
