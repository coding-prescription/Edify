package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import org.junit.Test;

import static com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackServiceLifecycle.Action.KEEP_PLAYING;
import static com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackServiceLifecycle.Action.STOP_PAUSED;
import static com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackServiceLifecycle.Action.STOP_TIMEOUT;
import static com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackServiceLifecycle.Action.WAIT_FOR_PLAYBACK;
import static com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackServiceLifecycle.HANDOFF_TIMEOUT_MS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class PlaybackServiceLifecycleTest {
    private final PlaybackServiceLifecycle lifecycle = new PlaybackServiceLifecycle();

    @Test
    public void automaticAdvanceKeepsServiceThroughEndedIdleAndBuffering() {
        assertEquals(KEEP_PLAYING, lifecycle.onPlayerState(true, true, 0));
        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(true, false, 1_000)); // ended
        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(true, false, 1_050)); // idle
        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(true, false, 6_800)); // buffering
        assertEquals(KEEP_PLAYING, lifecycle.onPlayerState(true, true, 8_000));
        assertFalse(lifecycle.isWaiting());
    }

    @Test
    public void replacementEngineCanPrepareBeforePlayIntentIsRestored() {
        lifecycle.onPlayerState(true, true, 0);
        lifecycle.onPlayerState(true, false, 1_000);
        lifecycle.onPlaybackTransition(3_000);

        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(false, false, 4_000));
        assertEquals(HANDOFF_TIMEOUT_MS - 3_000, lifecycle.remainingMs(4_000));
        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(true, false, 6_000));
        assertEquals(KEEP_PLAYING, lifecycle.onPlayerState(true, true, 7_000));
    }

    @Test
    public void scheduledFrameRatePauseKeepsTheService() {
        lifecycle.onPlayerState(true, true, 0);
        lifecycle.onPlaybackTransition(1_000);

        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(false, false, 1_000));
        assertEquals(KEEP_PLAYING, lifecycle.onPlayerState(true, true, 5_000));
    }

    @Test
    public void explicitPauseDuringAQueueHandoffStopsImmediately() {
        lifecycle.onPlayerState(true, true, 0);
        lifecycle.onPlayerState(true, false, 1_000);

        assertEquals(STOP_PAUSED, lifecycle.onPlayerState(false, false, 2_000));
        lifecycle.reset();
        assertFalse(lifecycle.isWaiting());
    }

    @Test
    public void queueExhaustionAndRepeatedFailedRecoveryHaveAFixedDeadline() {
        lifecycle.onPlayerState(true, true, 0);
        lifecycle.onPlayerState(true, false, 1_000);
        lifecycle.onPlaybackTransition(20_000);
        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(false, false, 21_000));
        assertEquals(WAIT_FOR_PLAYBACK,
                lifecycle.onPlayerState(true, false, 1_000 + HANDOFF_TIMEOUT_MS - 1));
        assertEquals(STOP_TIMEOUT, lifecycle.onPlayerState(true, false, 1_000 + HANDOFF_TIMEOUT_MS));
    }

    @Test
    public void resumedPlaybackResetsTheDeadlineForTheNextTrack() {
        lifecycle.onPlayerState(true, true, 0);
        lifecycle.onPlayerState(true, false, 1_000);
        lifecycle.onPlayerState(true, true, 7_000);
        lifecycle.onPlayerState(true, false, 10_000);

        assertEquals(HANDOFF_TIMEOUT_MS, lifecycle.remainingMs(10_000));
        assertEquals(WAIT_FOR_PLAYBACK, lifecycle.onPlayerState(true, false, 1_000 + HANDOFF_TIMEOUT_MS));
    }
}
