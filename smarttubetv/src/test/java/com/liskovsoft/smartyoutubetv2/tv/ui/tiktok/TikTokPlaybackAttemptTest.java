package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.os.Handler;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;
import static com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokPlaybackAttempt.Play.REMOTE;
import static com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokPlaybackAttempt.Play.REPEAT;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27, application = android.app.Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class TikTokPlaybackAttemptTest {
    @Test
    public void readinessAndPlaybackStateCancelTheRightTimers() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        receive(attempt, "wrapperReady", "null");
        receive(attempt, "onPlayerReady", "null");
        receive(attempt, "onPlayerReady", "null");
        assertEquals(1, observer.readiness);
        attempt.playRequested(REMOTE);
        for (int state : new int[]{-1, 2, 3, 1}) receive(attempt, "onStateChange", Integer.toString(state));
        receive(attempt, "onCurrentTime", "{\"currentTime\":1,\"duration\":20}");
        advance(30_000);
        assertEquals(Arrays.asList(-1, 2, 3, 1), observer.states);
        assertEquals(1, observer.time, 0);
        assertTrue(observer.issues.isEmpty());
    }

    @Test
    public void startupTimeoutsIdentifyTheMissingSignalAndKeepControlsAvailable() {
        Observer noBridge = new Observer();
        TikTokPlaybackAttempt attempt = start(noBridge);
        advance(TikTokPlaybackAttempt.READY_TIMEOUT_MS);
        assertIssue(noBridge, TikTokPlaybackAttempt.Issue.BRIDGE_TIMEOUT);
        attempt.close();

        Observer observer = new Observer();
        attempt = start(observer);
        receive(attempt, "wrapperReady", "null");
        advance(TikTokPlaybackAttempt.READY_TIMEOUT_MS);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.READY_TIMEOUT);
        receive(attempt, "onPlayerReady", "null");
        assertTrue(attempt.isReady());
        attempt.playRequested(REMOTE);
        receive(attempt, "onStateChange", "3");
        advance(TikTokPlaybackAttempt.PLAY_TIMEOUT_MS - 1);
        assertEquals(1, observer.issues.size());
        advance(1);
        assertEquals(Arrays.asList(TikTokPlaybackAttempt.Issue.READY_TIMEOUT,
                TikTokPlaybackAttempt.Issue.PLAY_TIMEOUT), observer.issues);
        assertTrue(attempt.isReady());
        receive(attempt, "onStateChange", "1");
        assertEquals(Arrays.asList(3, 1), observer.states);
    }

    @Test
    public void explicitAutoplayRejectionKeepsThePlayerAndCancelsPlayTimeout() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        receive(attempt, "onPlayerReady", "null");
        attempt.playRequested(REMOTE);
        receive(attempt, "onError", "4");
        error(attempt, 3002, "AUTOPLAY_ERROR");
        receive(attempt, "onStateChange", "2");
        advance(30_000);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.AUTOPLAY);
        assertTrue(attempt.isReady());
        receive(attempt, "onStateChange", "1");
        assertEquals(Arrays.asList(2, 1), observer.states);
        assertTrue(observer.logs.stream().anyMatch(line -> line.contains("code=3002 type=AUTOPLAY_ERROR")));
    }

    @Test
    public void earlyAutoplayRejectionPreventsAnAutomaticPlayAfterReadiness() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer, true);
        error(attempt, 3002, "AUTOPLAY_ERROR");
        receive(attempt, "onPlayerReady", "null");
        assertEquals(1, observer.readiness);
        assertEquals(Collections.emptyList(), observer.commands);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.AUTOPLAY);
    }

    @Test
    public void providerCodesAreDistinctAndUntrustedDiagnosticTextIsFiltered() {
        TikTokPlaybackAttempt.Issue[] issues = {TikTokPlaybackAttempt.Issue.INVALID_VIDEO,
                TikTokPlaybackAttempt.Issue.SERVER_ERROR, TikTokPlaybackAttempt.Issue.PLAYBACK_ERROR,
                TikTokPlaybackAttempt.Issue.PROVIDER_ERROR};
        int[] codes = {1001, 2001, 3001, 9000};
        for (int i = 0; i < codes.length; i++) {
            Observer observer = new Observer();
            TikTokPlaybackAttempt attempt = start(observer);
            receive(attempt, "onPlayerError", "{\"errorCode\":\"3002\"}");
            assertTrue(observer.issues.isEmpty());
            String type = i == 3 ? "opaque remote text" : issues[i].name();
            error(attempt, codes[i], type);
            assertIssue(observer, issues[i]);
            assertTrue(observer.logs.stream().anyMatch(line ->
                    line.contains("type=" + (type.equals("opaque remote text") ? "unrecognized" : type))));
            assertFalse(observer.logs.stream().anyMatch(line -> line.contains("opaque remote text")));
            advance(30_000);
            assertEquals(1, observer.issues.size());
        }
    }

    @Test
    public void closedAttemptIgnoresLateEventsAndCannotFireDuringRetryOfTheSamePost() {
        Observer old = new Observer();
        TikTokPlaybackAttempt first = start(old);
        receive(first, "onPlayerReady", "null");
        first.playRequested(REMOTE);
        advance(10_000);
        first.close();
        Observer retry = new Observer();
        TikTokPlaybackAttempt second = start(retry);
        error(first, 3001, "PLAYBACK_ERROR");
        receive(first, "onStateChange", "1");
        second.receive("{\"post\":\"456\",\"type\":\"onPlayerReady\"}");
        advance(5_000);
        assertTrue(old.issues.isEmpty());
        assertTrue(old.states.isEmpty());
        assertEquals(0, retry.readiness);
        receive(second, "onPlayerReady", "null");
        second.playRequested(REMOTE);
        second.pauseRequested();
        advance(30_000);
        assertEquals(1, retry.readiness);
        assertTrue(retry.issues.isEmpty());
    }

    @Test
    public void playingBeforeReadyIsEvidenceOfStartupWithoutADuplicatePlayRequest() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        receive(attempt, "onStateChange", "1");
        receive(attempt, "onPlayerReady", "null");
        advance(30_000);
        assertEquals(1, observer.readiness);
        assertEquals(Collections.emptyList(), observer.commands);
        assertEquals(Collections.singletonList(1), observer.states);
        assertTrue(observer.issues.isEmpty());
    }

    @Test
    public void commandBridgeFailureIsSeparateFromProviderErrorsAndPlaybackTimeout() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        receive(attempt, "onPlayerReady", "null");
        attempt.playRequested(REMOTE);
        attempt.commandRejected();
        advance(30_000);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.COMMAND_BRIDGE);
        assertTrue(attempt.isReady());
    }

    @Test
    public void playBeforeReadinessQueuesAndRetriesOnlyOnceOnAnUnobservableEmbed() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer, true);
        attempt.playRequested(REMOTE);
        assertTrue(observer.commands.isEmpty());
        receive(attempt, "iframeLoaded", "null");
        assertEquals(Collections.singletonList("REMOTE:false"), observer.commands);
        advance(TikTokPlaybackAttempt.PLAY_RETRY_MS);
        receive(attempt, "iframeLoaded", "null");
        receive(attempt, "onPlayerReady", "null");
        advance(TikTokPlaybackAttempt.PLAY_TIMEOUT_MS);
        assertEquals(Arrays.asList("REMOTE:false", "REMOTE:false"), observer.commands);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.PLAY_TIMEOUT);
    }

    @Test
    public void delayedInitializationKeepsTheQueuedRequestAndRejectCountersHidePayloads() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        attempt.playRequested(REMOTE);
        attempt.receive("opaque invalid payload");
        attempt.receive("{\"post\":\"456\",\"type\":\"onPlayerReady\"}");
        receive(attempt, "opaque unknown event", "null");
        receive(attempt, "bridgeCounter", "{\"bucket\":\"source\",\"count\":2}");
        advance(TikTokPlaybackAttempt.READY_TIMEOUT_MS);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.BRIDGE_TIMEOUT);
        assertTrue(observer.commands.isEmpty());
        assertTrue(observer.logs.contains("native bridge rejected count=2"));
        assertTrue(observer.logs.contains("native bridge unknown count=1"));
        assertTrue(observer.logs.contains("iframe event counter bucket=source count=2"));
        assertFalse(observer.logs.stream().anyMatch(line -> line.contains("opaque")));
        receive(attempt, "iframeLoaded", "null");
        assertEquals(Collections.singletonList("REMOTE:false"), observer.commands);
        receive(attempt, "onStateChange", "1");
        advance(TikTokPlaybackAttempt.PLAY_TIMEOUT_MS);
        assertEquals(1, observer.commands.size());
        assertEquals(1, observer.issues.size());
    }

    @Test
    public void clockProgressRecoversAfterTimeoutWithoutAReadinessEvent() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        receive(attempt, "wrapperReady", "null");
        receive(attempt, "iframeLoaded", "null");
        advance(TikTokPlaybackAttempt.READY_TIMEOUT_MS);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.READY_TIMEOUT);
        clock(attempt, 0.0);
        assertEquals(0, observer.readiness);
        assertTrue(observer.states.isEmpty());
        clock(attempt, 0.5);
        assertEquals(1, observer.readiness);
        assertEquals(Collections.singletonList(1), observer.states);
        assertEquals(0.5, observer.time, 0);
        receive(attempt, "onPlayerReady", "null");
        assertEquals(1, observer.readiness);
        assertTrue(observer.commands.isEmpty());
    }

    @Test
    public void automaticPlayStopsRetryingWhenBufferingAndFallbackWaitsForUser() {
        Observer clean = new Observer();
        TikTokPlaybackAttempt auto = start(clean, true);
        receive(auto, "iframeLoaded", "null");
        receive(auto, "onStateChange", "3");
        receive(auto, "onPlayerReady", "null");
        advance(TikTokPlaybackAttempt.PLAY_RETRY_MS);
        assertEquals(Collections.singletonList("AUTOMATIC:false"), clean.commands);
        auto.close();

        Observer fallback = new Observer();
        TikTokPlaybackAttempt manual = start(fallback);
        receive(manual, "iframeLoaded", "null");
        receive(manual, "onPlayerReady", "null");
        assertTrue(fallback.commands.isEmpty());
        manual.playRequested(REMOTE);
        assertEquals(Collections.singletonList("REMOTE:false"), fallback.commands);
    }

    @Test
    public void repeatOneUsesTheSameAttemptAndModeChangesApplyAtTheNextCompletion() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        TikTokSequence<String> queue = new TikTokSequence<>();
        queue.setSource(Arrays.asList("123", "456"), "123");
        queue.cycleRepeat();
        queue.cycleRepeat();
        List<String> targets = new ArrayList<>();
        observer.onComplete = () -> {
            String target = queue.adjacent("123", 1, true);
            targets.add(target);
            if ("123".equals(target)) attempt.playRequested(REPEAT);
        };
        receive(attempt, "onStateChange", "1");
        receive(attempt, "onStateChange", "2");
        receive(attempt, "onStateChange", "0");
        receive(attempt, "onStateChange", "0");
        assertEquals(Collections.singletonList("REPEAT:true"), observer.commands);
        assertEquals(Collections.singletonList("123"), targets);
        receive(attempt, "onStateChange", "1");
        queue.cycleRepeat();
        advance(600);
        receive(attempt, "onStateChange", "0");
        assertEquals(Arrays.asList("123", "456"), targets);
        assertEquals(2, observer.completions);
    }

    @Test
    public void explicitPauseCancelsRepeatRetryAndDisarmsCompletion() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        observer.onComplete = () -> attempt.playRequested(REPEAT);
        receive(attempt, "onStateChange", "1");
        receive(attempt, "onStateChange", "0");
        attempt.pauseRequested();
        receive(attempt, "onStateChange", "1");
        receive(attempt, "onStateChange", "0");
        advance(TikTokPlaybackAttempt.PLAY_TIMEOUT_MS);
        assertEquals(1, observer.completions);
        assertEquals(Collections.singletonList("REPEAT:true"), observer.commands);
        assertTrue(observer.issues.isEmpty());
    }

    @Test
    public void invalidVideoEndsAttemptAndCancelsQueuedCommands() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer, true);
        attempt.playRequested(REMOTE);
        error(attempt, 1001, "INVALID_VIDEO");
        receive(attempt, "iframeLoaded", "null");
        receive(attempt, "onStateChange", "1");
        advance(30_000);
        assertIssue(observer, TikTokPlaybackAttempt.Issue.INVALID_VIDEO);
        assertTrue(observer.commands.isEmpty());
        assertTrue(observer.states.isEmpty());
    }

    @Test
    public void defaultDeadlineFiresBetweenClockSamplesOnASevenSecondPost() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        attempt.configureLoop(true, 0);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 5.6, 7.133333);
        advance(250);
        clock(attempt, 5.85, 7.133333);
        advance(380);
        assertTrue(observer.commands.isEmpty());
        advance(10);
        assertEquals(Collections.singletonList("EARLY_REPEAT:true"), observer.commands);
        clock(attempt, .05, 7.133333);
        advance(200);
        clock(attempt, .25, 7.133333);
        // A delayed old-cycle clock and ended event cannot complete a confirmed new pass.
        clock(attempt, 7.12, 7.133333);
        receive(attempt, "onStateChange", "0");
        assertEquals(0, observer.completions);
    }

    @Test
    public void delayedClockBurstsAndInterruptedDeadlinesDoNotRewind() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        attempt.configureLoop(true, 0);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 6.0, 7.133333);
        advance(1700);
        clock(attempt, 6.25, 7.133333);
        clock(attempt, 6.5, 7.133333);
        assertTrue(observer.commands.isEmpty());
        clock(attempt, 5.6, 7.133333);
        advance(250);
        clock(attempt, 5.85, 7.133333);
        receive(attempt, "onStateChange", "3");
        advance(1000);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 5.6, 7.133333);
        advance(250);
        clock(attempt, 5.85, 7.133333);
        attempt.configureLoop(false, 0);
        advance(1000);
        assertTrue(observer.commands.isEmpty());
    }

    @Test
    public void repeatsOneHundredTwentyCyclesWithChangingDispatchDelayAndBuffering() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        attempt.configureLoop(true, 0);
        receive(attempt, "onStateChange", "1");
        double total = 7.133333;
        for (int cycle = 0; cycle < 120; cycle++) {
            for (int tick = 0; tick < 31 && observer.commands.size() == cycle; tick++) {
                clock(attempt, tick * .23, total);
                if (observer.commands.size() == cycle) advance(230);
            }
            assertEquals(cycle + 1, observer.commands.size());
            assertEquals("EARLY_REPEAT:true", observer.commands.get(cycle));
            long dispatch = 35 + (cycle % 9) * 26;
            advance(dispatch);
            attempt.rewindDispatchResult(dispatch, true);
            receive(attempt, "onStateChange", "3");
            advance(175);
            clock(attempt, 0, total);
            receive(attempt, "onStateChange", "1");
        }
        assertEquals(0, observer.completions);
    }

    @Test
    public void nearEndCustomEndpointIsWarnedAndDispatchLeadAdaptsWithoutChangingIt() {
        TikTokLoopClock clock = new TikTokLoopClock();
        clock.configure(true, 6.95);
        clock.sample(5.9, 7.133333, true, 1000);
        clock.sample(6.15, 7.133333, true, 1250);
        long firstDeadline = clock.deadline(1250);
        assertTrue(firstDeadline > 1250);
        assertTrue(clock.nearNaturalEnd(6.95));
        assertFalse(clock.nearNaturalEnd(5.9));
        for (int i = 0; i < 8; i++) clock.recordDispatch(260);
        assertTrue(clock.deadline(1250) < firstDeadline);
        assertEquals(6.95, clock.selectedEndpoint(), 0);
        assertTrue(clock.safetyMarginMs() >= 900);
        clock.sample(.7, 1.25, true, 2000);
        assertEquals(250, clock.safetyMarginMs());
    }

    @Test
    public void stalePlayingClockMakesTheEditorUnavailableUntilClockProgressReturns() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        receive(attempt, "onStateChange", "1");
        assertFalse(attempt.hasLoopClock());
        clock(attempt, 1);
        advance(200);
        clock(attempt, 1.2);
        assertTrue(attempt.hasLoopClock());
        advance(3500);
        assertFalse(attempt.hasLoopClock());
        clock(attempt, 4.7);
        advance(200);
        clock(attempt, 4.9);
        assertTrue(attempt.hasLoopClock());
    }

    @Test
    public void confirmedRewindRearmsCustomLoopInTheSameAttempt() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        attempt.configureLoop(true, 1.5);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 1.4);
        advance(200);
        clock(attempt, 1.6);
        assertEquals(Collections.singletonList("EARLY_REPEAT:true"), observer.commands);
        clock(attempt, 1.8);
        clock(attempt, 0);
        clock(attempt, 1.8);
        for (int step = 1; step <= 8; step++) {
            advance(200);
            clock(attempt, step / 5.0);
        }
        assertEquals(Arrays.asList("EARLY_REPEAT:true", "EARLY_REPEAT:true"), observer.commands);
        assertEquals(0, observer.completions);
    }

    @Test
    public void unconfirmedPreEndSeekFallsBackOnceOnNaturalCompletion() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        observer.onComplete = () -> attempt.playRequested(REPEAT);
        attempt.configureLoop(true, 8);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 7.9);
        advance(200);
        clock(attempt, 8.1);
        attempt.rewindDispatchResult(198, true);
        receive(attempt, "onStateChange", "2");
        receive(attempt, "onStateChange", "0");
        receive(attempt, "onStateChange", "0");
        assertEquals(Arrays.asList("EARLY_REPEAT:true", "REPEAT:true"), observer.commands);
        assertEquals(1, observer.completions);
        receive(attempt, "onStateChange", "1");
        receive(attempt, "onStateChange", "0");
        assertEquals(1, observer.completions);
    }

    @Test
    public void expiredRewindDoesNotRetryUntilNaturalCompletionAndNewCycle() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        observer.onComplete = () -> attempt.playRequested(REPEAT);
        attempt.configureLoop(true, 8);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 7.9);
        advance(200);
        clock(attempt, 8.1);
        advance(TikTokPlaybackAttempt.REWIND_CONFIRMATION_MS);
        assertFalse(attempt.hasLoopClock());
        clock(attempt, 15);
        assertEquals(Collections.singletonList("EARLY_REPEAT:true"), observer.commands);
        receive(attempt, "onStateChange", "0");
        assertEquals(Arrays.asList("EARLY_REPEAT:true", "REPEAT:true"), observer.commands);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 0);
        advance(200);
        clock(attempt, .2);
        assertTrue(attempt.hasLoopClock());
    }

    @Test
    public void confirmedRewindCanResumeAProviderPauseButNeverAnExplicitPause() {
        for (boolean explicit : new boolean[] {false, true}) {
            Observer observer = new Observer();
            TikTokPlaybackAttempt attempt = start(observer);
            attempt.configureLoop(true, 8);
            receive(attempt, "onStateChange", "1");
            clock(attempt, 7.9);
            advance(200);
            clock(attempt, 8.1);
            receive(attempt, "onStateChange", "2");
            clock(attempt, .1);
            if (explicit) attempt.pauseRequested();
            advance(400);
            assertEquals(explicit ? Collections.singletonList("EARLY_REPEAT:true")
                    : Arrays.asList("EARLY_REPEAT:true", "REMOTE:false"), observer.commands);
            attempt.close();
        }
    }

    @Test
    public void explicitPauseDuringPendingEarlyRewindPreventsAutomaticRecovery() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        attempt.configureLoop(true, 8);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 7.9);
        advance(200);
        clock(attempt, 8.1);
        attempt.pauseRequested();
        receive(attempt, "onStateChange", "2");
        receive(attempt, "onStateChange", "0");
        advance(TikTokPlaybackAttempt.REWIND_CONFIRMATION_MS);
        assertEquals(Collections.singletonList("EARLY_REPEAT:true"), observer.commands);
        assertEquals(0, observer.completions);
    }

    @Test
    public void bufferingPauseSeekAndModeChangesRequireFreshAdvancement() {
        Observer observer = new Observer();
        TikTokPlaybackAttempt attempt = start(observer);
        attempt.configureLoop(true, 8);
        receive(attempt, "onStateChange", "1");
        clock(attempt, 7.9);
        receive(attempt, "onStateChange", "3");
        clock(attempt, 8.1);
        receive(attempt, "onStateChange", "1");
        attempt.pauseRequested();
        clock(attempt, 8.2);
        assertTrue(observer.commands.isEmpty());
        attempt.playRequested(TikTokPlaybackAttempt.Play.REMOTE);
        receive(attempt, "onStateChange", "1");
        attempt.seekRequested(4);
        clock(attempt, 8.3);
        clock(attempt, 8.4);
        clock(attempt, 4);
        advance(100);
        clock(attempt, 4.1);
        assertEquals(Collections.singletonList("REMOTE:false"), observer.commands);
        attempt.configureLoop(false, 8);
        clock(attempt, 7.9);
        advance(200);
        clock(attempt, 8.1);
        receive(attempt, "onStateChange", "0");
        assertEquals(1, observer.completions);
        assertEquals(Collections.singletonList("REMOTE:false"), observer.commands);
        attempt.close();
        clock(attempt, 19.6);
        assertEquals(1, observer.completions);
    }

    private static void clock(TikTokPlaybackAttempt attempt, double seconds) {
        clock(attempt, seconds, 20);
    }

    private static void clock(TikTokPlaybackAttempt attempt, double seconds, double duration) {
        receive(attempt, "onCurrentTime", "{\"currentTime\":" + seconds + ",\"duration\":" + duration + "}");
    }

    private static TikTokPlaybackAttempt start(Observer observer) {
        return start(observer, false);
    }

    private static TikTokPlaybackAttempt start(Observer observer, boolean autoplay) {
        TikTokPlaybackAttempt attempt = new TikTokPlaybackAttempt(
                new Handler(Looper.getMainLooper()), "123", observer, observer.logs::add, autoplay);
        attempt.start();
        return attempt;
    }

    private static void receive(TikTokPlaybackAttempt attempt, String type, String value) {
        attempt.receive("{\"post\":\"123\",\"type\":\"" + type + "\",\"value\":" + value + "}");
    }

    private static void error(TikTokPlaybackAttempt attempt, int code, String type) {
        receive(attempt, "onPlayerError", "{\"errorCode\":" + code + ",\"errorType\":\"" + type + "\"}");
    }

    private static void advance(long milliseconds) {
        shadowOf(Looper.getMainLooper()).idleFor(milliseconds, TimeUnit.MILLISECONDS);
    }

    private static void assertIssue(Observer observer, TikTokPlaybackAttempt.Issue issue) {
        assertEquals(Collections.singletonList(issue), observer.issues);
    }

    private static final class Observer implements TikTokPlaybackAttempt.Events {
        final List<String> commands = new ArrayList<>();
        int readiness;
        int completions;
        Runnable onComplete = () -> { };
        final List<Integer> states = new ArrayList<>();
        final List<TikTokPlaybackAttempt.Issue> issues = new ArrayList<>();
        final List<String> logs = new ArrayList<>();
        double time;

        @Override public void ready() { readiness++; }
        @Override public void sendPlay(TikTokPlaybackAttempt.Play request, boolean rewind) {
            commands.add(request + ":" + rewind);
        }
        @Override public void completed() {
            completions++;
            onComplete.run();
        }
        @Override public void state(int state) { states.add(state); }
        @Override public void time(double elapsed, double duration) { time = elapsed; }
        @Override public void issue(TikTokPlaybackAttempt.Issue issue) { issues.add(issue); }
    }
}
