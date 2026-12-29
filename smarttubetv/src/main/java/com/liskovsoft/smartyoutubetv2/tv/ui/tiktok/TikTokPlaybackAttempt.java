package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.os.Handler;
import android.os.SystemClock;

import org.json.JSONException;
import org.json.JSONObject;

final class TikTokPlaybackAttempt {
    enum Issue {
        BRIDGE_TIMEOUT("Native controls did not connect · Use embedded controls", false),
        READY_TIMEOUT("TikTok did not report playback status · Use embedded controls", false),
        PLAY_TIMEOUT("Playback status unconfirmed · Select Play or use embedded controls", false),
        COMMAND_BRIDGE("Player did not receive the command · Use embedded controls", false),
        AUTOPLAY("Autoplay blocked · Use embedded controls and select Play", false),
        INVALID_VIDEO("TikTok reports this video is unavailable in the embedded player", true),
        SERVER_ERROR("TikTok server error · Select Retry", true),
        PLAYBACK_ERROR("TikTok could not play this video · Select Retry", true),
        PROVIDER_ERROR("TikTok reported a player error · Select Retry", true),
        WEBVIEW_LOAD("Could not load the TikTok player · Check connection and retry", true),
        RENDERER_EXIT("TikTok player closed · Select Retry", true);

        final String message;
        final boolean terminal;

        Issue(String message, boolean terminal) {
            this.message = message;
            this.terminal = terminal;
        }
    }

    enum Play { AUTOMATIC, REMOTE, REPEAT, EARLY_REPEAT }

    interface Events {
        void sendPlay(Play request, boolean rewind);
        void completed();
        void ready();
        void state(int state);
        void time(double elapsed, double duration);
        void issue(Issue issue);
        default void loopUnconfirmed() {}
    }

    interface Diagnostic {
        void log(String message);
    }

    static final long READY_TIMEOUT_MS = 20_000;
    static final long PLAY_TIMEOUT_MS = 15_000;
    static final long PLAY_RETRY_MS = 2_000;
    static final long REWIND_CONFIRMATION_MS = 3_000;

    private final Handler handler;
    private final String post;
    private final Events events;
    private final Diagnostic diagnostic;
    private final Runnable timeout = this::timedOut;
    private final Runnable retry = this::retryPlay;
    private final boolean autoplay;
    private final TikTokLoopClock loop = new TikTokLoopClock();
    private final Runnable loopTimeout = this::rewindTimedOut;
    private final Runnable rewindDeadline = this::scheduleRewind;
    private final Runnable resumeRewind = this::resumeConfirmedRewind;
    private long lastCompletionAt = -1;
    private boolean frameLoaded;
    private boolean userTransport;
    private boolean paused;
    private boolean completionArmed;
    private Play pendingPlay;
    private boolean retried;
    private double lastTime = -1;
    private double lastDuration;
    private int rejected;
    private int unknown;
    private boolean closed;
    private boolean wrapperReady;
    private boolean ready;
    private boolean waitingForPlayback;
    private boolean autoplayBlocked;
    private boolean loggedTime;
    private Integer state;
    private long timerStarted;

    TikTokPlaybackAttempt(Handler handler, String post, Events events, Diagnostic diagnostic, boolean autoplay) {
        this.handler = handler;
        this.post = post;
        this.events = events;
        this.diagnostic = diagnostic;
        this.autoplay = autoplay;
    }

    private void rewindTimedOut() {
        loop.rewindTimedOut();
        diagnostic.log("pre-end rewind unconfirmed");
        if (!paused) events.loopUnconfirmed();
    }

    private void resumeConfirmedRewind() {
        if (!closed && !paused && state != null && state == 2) {
            diagnostic.log("resume confirmed rewind after provider pause");
            playRequested(Play.REMOTE);
        }
    }

    void configureLoop(boolean repeatOne, double endpoint) {
        handler.removeCallbacks(resumeRewind);
        handler.removeCallbacks(rewindDeadline);
        loop.interrupt();
        loop.configure(repeatOne, endpoint);
    }

    boolean endpointNearNaturalEnd(double endpoint) {
        return loop.nearNaturalEnd(endpoint);
    }

    private boolean isPlaying() {
        return !closed && !paused && state != null && state == 1;
    }

    private void scheduleRewind() {
        handler.removeCallbacks(rewindDeadline);
        if (!isPlaying()) return;
        long now = SystemClock.uptimeMillis();
        long deadline = loop.deadline(now);
        if (deadline < 0) return;
        if (deadline > now) {
            handler.postAtTime(rewindDeadline, deadline);
            return;
        }
        loop.requestRewind(now);
        diagnostic.log("early rewind endpoint=" + loop.selectedEndpoint() + " marginMs=" + loop.effectiveLeadMs()
                + " naturalSafetyMs=" + loop.safetyMarginMs()
                + " position=" + loop.confirmedPosition() + " sampleAgeMs=" + loop.sampleAge(now));
        events.sendPlay(Play.EARLY_REPEAT, true);
        if (loop.rewindPending()) handler.postDelayed(loopTimeout, REWIND_CONFIRMATION_MS);
    }

    void rewindDispatchResult(long delayMs, boolean posted) {
        if (!loop.rewindPending()) return;
        diagnostic.log("early rewind dispatch latencyMs=" + delayMs + " posted=" + posted);
        if (posted) loop.recordDispatch(delayMs);
        else {
            handler.removeCallbacks(loopTimeout);
            rewindTimedOut();
        }
    }

    boolean hasLoopClock() {
        return loop.isUsable(!paused && state != null && state == 1, SystemClock.uptimeMillis());
    }

    double confirmedLoopPosition() {
        return loop.confirmedPosition();
    }

    void seekRequested(double time) {
        handler.removeCallbacks(resumeRewind);
        resetClock();
        handler.removeCallbacks(loopTimeout);
        handler.removeCallbacks(rewindDeadline);
        loop.manualSeek(time);
    }

    void start() {
        schedule(READY_TIMEOUT_MS);
    }

    boolean isReady() {
        return ready && !closed;
    }

    void playRequested(Play request) {
        if (closed || (request == Play.REPEAT && paused)) return;
        if (request == Play.REMOTE) userTransport = true;
        if (request == Play.REPEAT) {
            // The next clock sample starts a new pass after the rewind.
            resetClock();
        }
        paused = false;
        pendingPlay = request;
        retried = false;
        handler.removeCallbacks(retry);
        if (frameLoaded || ready) dispatchPlay(request == Play.REPEAT);
        else diagnostic.log("play queued until iframe initialization");
    }

    private void dispatchPlay(boolean rewind) {
        waitingForPlayback = true;
        schedule(PLAY_TIMEOUT_MS);
        diagnostic.log("dispatch play source=" + pendingPlay + " rewind=" + rewind);
        events.sendPlay(pendingPlay, rewind);
        // A second documented Play is safe if the first reached the iframe before its listener.
        if (!retried && pendingPlay != null) handler.postDelayed(retry, PLAY_RETRY_MS);
    }

    private void retryPlay() {
        if (pendingPlay == null || paused || closed || (state != null && state == 3)) return;
        retried = true;
        diagnostic.log("retry unconfirmed play once");
        events.sendPlay(pendingPlay, false);
    }

    void pauseRequested() {
        userTransport = true;
        paused = true;
        handler.removeCallbacks(resumeRewind);
        handler.removeCallbacks(rewindDeadline);
        loop.interrupt();
        completionArmed = false;
        if (pendingPlay != null || waitingForPlayback) {
            boolean stillStarting = !ready && !frameLoaded;
            cancelTimer();
            if (stillStarting) schedule(READY_TIMEOUT_MS);
        }
    }

    void resetClock() {
        lastTime = -1;
    }

    void commandRejected() {
        cancelTimer();
        report(Issue.COMMAND_BRIDGE);
    }

    void rejectedMessage() {
        if (closed) return;
        rejected++;
        if ((rejected & (rejected - 1)) == 0) diagnostic.log("native bridge rejected count=" + rejected);
    }

    void receive(String data) {
        if (closed) return;
        if (data == null || data.length() > 512) {
            rejectedMessage();
            return;
        }
        try {
            JSONObject event = new JSONObject(data);
            if (!post.equals(event.opt("post"))) {
                rejectedMessage();
                return;
            }
            switch (event.getString("type")) {
                case "wrapperReady":
                    wrapperReady = true;
                    diagnostic.log("bridge wrapperReady");
                    break;
                case "iframeUrl":
                    String url = event.getString("value");
                    if (url.startsWith("https://www.tiktok.com/player/v1/" + post + "?")
                            && url.matches("[a-zA-Z0-9:/?.&=_-]+")) {
                        diagnostic.log("iframe url=" + url);
                    } else rejectedMessage();
                    break;
                case "iframeLoaded":
                    if (!frameLoaded) {
                        frameLoaded = true;
                        diagnostic.log("iframe load event");
                        if (pendingPlay != null && !waitingForPlayback) dispatchPlay(false);
                        else maybeAutoPlay();
                    }
                    break;
                case "onPlayerReady":
                    diagnostic.log("event onPlayerReady");
                    if (!ready) {
                        markReady();
                        if (pendingPlay != null && !waitingForPlayback) dispatchPlay(false);
                        else maybeAutoPlay();
                    }
                    break;
                case "bridgeCounter":
                    JSONObject counter = event.getJSONObject("value");
                    String bucket = counter.getString("bucket");
                    int count = integer(counter.get("count"));
                    if (bucket.matches("origin|source|marker|payload|unknown|ignored") && count > 0) {
                        diagnostic.log("iframe event counter bucket=" + bucket + " count=" + count);
                    } else rejectedMessage();
                    break;
                case "onStateChange":
                    updateState(integer(event.get("value")));
                    break;
                case "onCurrentTime":
                    updateTime(event.getJSONObject("value"));
                    break;
                case "onPlayerError":
                    providerError(event.getJSONObject("value"));
                    break;
                case "onError":
                    diagnostic.log("event onError legacyCode=" + integer(event.get("value")));
                    break;
                default:
                    unknown++;
                    if ((unknown & (unknown - 1)) == 0) diagnostic.log("native bridge unknown count=" + unknown);
                    break;
            }
        } catch (JSONException invalid) {
            rejectedMessage();
        }
    }

    private void markReady() {
        ready = true;
        if (!waitingForPlayback) handler.removeCallbacks(timeout);
        diagnostic.log("player bridge synchronized");
        events.ready();
    }

    private void maybeAutoPlay() {
        if (autoplay && !autoplayBlocked && !userTransport && pendingPlay == null && !completionArmed) {
            userTransport = true;
            playRequested(Play.AUTOMATIC);
        }
    }

    private void updateState(int next) throws JSONException {
        if (next < -1 || next > 3) throw new JSONException("Invalid state");
        long now = SystemClock.uptimeMillis();
        if (next == 0 && (loop.recentlyRewound(now)
                || lastCompletionAt >= 0 && now - lastCompletionAt < completionGuardMs())) return;
        if (next != 2) handler.removeCallbacks(resumeRewind);
        if (next != 1) {
            handler.removeCallbacks(rewindDeadline);
            loop.interrupt();
        }
        if (state == null || state != next) {
            diagnostic.log("event onStateChange previous=" + state + " state=" + next);
            state = next;
        }
        if (next == 1) {
            playbackObserved();
        }
        events.state(next);
        if (next == 0) {
            if (loop.rewindPending()) {
                diagnostic.log("natural completion fallback after early rewind ageMs=" + loop.rewindAge(now));
            }
            handler.removeCallbacks(loopTimeout);
            loop.endPass();
            completeIfArmed();
        }
    }

    private long completionGuardMs() {
        return lastDuration > 0 ? Math.min(750, Math.round(lastDuration * 250)) : 500;
    }

    private void completeIfArmed() {
        if (completionArmed && !paused) {
            handler.removeCallbacks(loopTimeout);
            completionArmed = false;
            lastCompletionAt = SystemClock.uptimeMillis();
            diagnostic.log("natural completion accepted position=" + loop.confirmedPosition());
            resetClock();
            events.completed();
        }
    }

    private void playbackObserved() {
        if (!ready) markReady();
        userTransport = true;
        if (!paused && !completionArmed) {
            completionArmed = true;
            diagnostic.log("completion armed by playback evidence");
        }
        cancelTimer();
    }

    private void updateTime(JSONObject time) throws JSONException {
        Object currentTime = time.get("currentTime");
        Object totalTime = time.get("duration");
        if (!(currentTime instanceof Number) || !(totalTime instanceof Number)) {
            throw new JSONException("Invalid playback time");
        }
        double elapsed = ((Number) currentTime).doubleValue();
        double duration = ((Number) totalTime).doubleValue();
        if (!(elapsed >= 0 && duration > 0 && duration <= 86_400 && elapsed <= duration + 1)) {
            throw new JSONException("Invalid playback time");
        }
        if (!loggedTime) {
            loggedTime = true;
            diagnostic.log("event onCurrentTime first elapsedSeconds=" + elapsed + " durationSeconds=" + duration);
        }
        boolean advanced = lastDuration == duration && lastTime >= 0 && elapsed > lastTime
                && (state == null || state != 2 && state != 3 && (state != 0
                || pendingPlay != null && lastTime <= 1 && elapsed <= 2)) && !paused;
        lastTime = elapsed;
        lastDuration = duration;
        if (advanced) {
            if (state == null || state != 1) {
                diagnostic.log("playback observed from advancing clock");
                state = 1;
                playbackObserved();
                events.state(1);
            } else playbackObserved();
        }
        double position = Math.min(elapsed, duration);
        long now = SystemClock.uptimeMillis();
        long rewindAge = loop.rewindPending() ? loop.rewindAge(now) : -1;
        if (loop.sample(position, duration, isPlaying(), now)) {
            handler.removeCallbacks(loopTimeout);
            diagnostic.log("rewind confirmed position=" + position + " requestAgeMs=" + rewindAge
                    + " rearm=near-zero clock followed by fresh advancement");
            if (!paused && state != null && state == 2 && loop.repeatsOne()) {
                // Let a provider-generated pause/ended transition settle before requesting Play.
                handler.postDelayed(resumeRewind, 350);
            }
        }
        events.time(position, duration);
        scheduleRewind();
    }

    private void providerError(JSONObject error) throws JSONException {
        int code = integer(error.get("errorCode"));
        Issue issue;
        String expectedType;
        switch (code) {
            case 1001: issue = Issue.INVALID_VIDEO; expectedType = "INVALID_VIDEO"; break;
            case 2001: issue = Issue.SERVER_ERROR; expectedType = "SERVER_ERROR"; break;
            case 3001: issue = Issue.PLAYBACK_ERROR; expectedType = "PLAYBACK_ERROR"; break;
            case 3002: issue = Issue.AUTOPLAY; expectedType = "AUTOPLAY_ERROR"; break;
            default: issue = Issue.PROVIDER_ERROR; expectedType = null; break;
        }
        Object reported = error.opt("errorType");
        String type = reported == null || reported == JSONObject.NULL ? "missing"
                : reported.equals(expectedType) ? expectedType : "unrecognized";
        diagnostic.log("event onPlayerError code=" + code + " type=" + type + " category=" + issue);
        if (issue == Issue.AUTOPLAY) {
            autoplayBlocked = true;
            if (pendingPlay != null || waitingForPlayback) cancelTimer();
        }
        report(issue);
    }

    private static int integer(Object value) throws JSONException {
        if (value instanceof Number) {
            Number number = (Number) value;
            if (number.doubleValue() == number.intValue()) return number.intValue();
        }
        throw new JSONException("Invalid integer");
    }

    private void schedule(long delay) {
        handler.removeCallbacks(timeout);
        timerStarted = SystemClock.uptimeMillis();
        handler.postDelayed(timeout, delay);
    }

    private void cancelTimer() {
        waitingForPlayback = false;
        pendingPlay = null;
        handler.removeCallbacks(retry);
        handler.removeCallbacks(timeout);
    }

    private void timedOut() {
        if (closed) return;
        Issue issue = waitingForPlayback ? Issue.PLAY_TIMEOUT
                : wrapperReady ? Issue.READY_TIMEOUT : Issue.BRIDGE_TIMEOUT;
        diagnostic.log("startup timeout reason=" + issue + " elapsedMs="
                + (SystemClock.uptimeMillis() - timerStarted) + " state=" + state);
        if (waitingForPlayback) cancelTimer();
        report(issue);
    }

    void report(Issue issue) {
        if (closed) return;
        diagnostic.log("issue=" + issue);
        if (issue.terminal) close();
        events.issue(issue);
    }

    void close() {
        closed = true;
        handler.removeCallbacks(resumeRewind);
        handler.removeCallbacks(rewindDeadline);
        handler.removeCallbacks(loopTimeout);
        cancelTimer();
    }
}
