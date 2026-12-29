package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

/** Estimates one cancellable rewind deadline from each credible advancing clock sample. */
final class TikTokLoopClock {
    static final double MINIMUM_SECONDS = 1.0;
    private static final long MAX_SAMPLE_INTERVAL_MS = 1500;
    private static final long CLOCK_FRESHNESS_MS = 3000;
    private static final long LATE_ENDED_WINDOW_MS = 750;
    private boolean repeatOne;
    private double endpoint;
    private double last = -1;
    private double duration;
    private double confirmedPosition = -1;
    private long sampledAt;
    private long lastAdvanceAt;
    private long cadence = 250;
    private long dispatchLatency = 120;
    private long seekLatency = 200;
    private double seekTarget = -1;
    private long rewindRequestedAt = -1;
    private boolean rewindTimedOut;
    private boolean usable;
    private boolean advancingSample;
    private long rewindObservedAt = -1;
    private boolean advancedAfterRewind;

    static double clampEndpoint(double endpoint, double duration) {
        if (Double.isNaN(endpoint) || Double.isInfinite(endpoint) || duration < MINIMUM_SECONDS) return duration;
        return Math.max(MINIMUM_SECONDS, Math.min(endpoint, duration));
    }

    void configure(boolean repeatOne, double endpoint) {
        this.repeatOne = repeatOne;
        this.endpoint = endpoint;
    }

    boolean repeatsOne() {
        return repeatOne;
    }

    boolean isUsable(boolean playing, long now) {
        return usable && !rewindTimedOut && seekTarget < 0
                && (!playing || now - lastAdvanceAt <= CLOCK_FRESHNESS_MS);
    }

    double confirmedPosition() {
        return confirmedPosition;
    }

    long sampleAge(long now) {
        return now - lastAdvanceAt;
    }

    long safetyMarginMs() {
        long adaptive = Math.max(900, Math.min(1500, cadence + dispatchLatency + seekLatency + 250));
        return Math.max(0, Math.min(adaptive, Math.round(1000 * (duration - MINIMUM_SECONDS))));
    }

    double selectedEndpoint() {
        return endpoint > 0 ? clampEndpoint(endpoint, duration) : duration;
    }

    boolean nearNaturalEnd(double draft) {
        return draft > 0 && (duration - clampEndpoint(draft, duration)) * 1000 < safetyMarginMs();
    }

    // The default cuts before the natural end. Custom endpoints keep their saved value and
    // compensate only for estimated dispatch and seek latency.
    private double dispatchPosition() {
        return selectedEndpoint() - effectiveLeadMs() / 1000.0;
    }

    long effectiveLeadMs() {
        long lead = endpoint > 0 ? Math.min(550, dispatchLatency + seekLatency) : safetyMarginMs();
        return Math.min(lead, Math.round(1000 * Math.max(0, selectedEndpoint() - MINIMUM_SECONDS)));
    }

    long deadline(long now) {
        long horizon = Math.max(500, Math.min(1100, 2 * cadence + 100));
        if (!repeatOne || !usable || rewindPending() || seekTarget >= 0 || last < 0
                || !advancingSample || sampleAge(now) > horizon || duration <= MINIMUM_SECONDS
                || last >= duration) return -1;
        long target = lastAdvanceAt + Math.round(1000 * (dispatchPosition() - last));
        long projectedEnd = lastAdvanceAt + Math.round(1000 * (duration - last));
        return target - lastAdvanceAt <= horizon && now < projectedEnd ? Math.max(now, target) : -1;
    }

    void requestRewind(long now) {
        rewindRequestedAt = now;
        rewindTimedOut = false;
        rewindObservedAt = -1;
        advancedAfterRewind = false;
    }

    boolean rewindPending() {
        // A timeout blocks a second seek in this pass. Ended or a confirmed rewind clears it.
        return rewindRequestedAt >= 0;
    }

    long rewindAge(long now) {
        return now - rewindRequestedAt;
    }

    void recordDispatch(long elapsedMs) {
        dispatchLatency = smooth(dispatchLatency, Math.min(450, elapsedMs));
    }

    void rewindTimedOut() {
        rewindTimedOut = true;
        interrupt();
    }

    void interrupt() {
        last = -1;
        advancingSample = false;
    }

    void manualSeek(double target) {
        endPass();
        seekTarget = target;
        confirmedPosition = -1;
    }

    /** Returns true only when the current rewind receives a plausible near-zero clock sample. */
    boolean sample(double position, double total, boolean playing, long now) {
        if (duration != total) {
            duration = total;
            interrupt();
            usable = false;
            confirmedPosition = -1;
        }
        boolean confirmedRewind = rewindPending() && position <= .75;
        if (rewindPending() && !confirmedRewind) return false;
        if (confirmedRewind) {
            long estimate = rewindAge(now) - dispatchLatency - Math.round(position * 1000);
            seekLatency = smooth(seekLatency, Math.max(60, Math.min(450, estimate)));
            endPass();
            rewindObservedAt = now;
            confirmedPosition = position;
        }
        if (seekTarget >= 0) {
            if (Math.abs(position - seekTarget) > .75) return false;
            seekTarget = -1;
            confirmedPosition = position;
            interrupt();
        }
        if (!playing || (rewindObservedAt >= 0 && position > (now - rewindObservedAt) / 1000.0 + 1)) {
            return confirmedRewind;
        }
        double delta = position - last;
        long interval = now - sampledAt;
        boolean advancing = last >= 0 && delta > 0 && interval >= 20 && interval <= MAX_SAMPLE_INTERVAL_MS
                && delta <= Math.max(0.35, interval / 1000.0 + 0.25);
        if (delta == 0) return confirmedRewind;
        advancingSample = advancing;
        last = position;
        sampledAt = now;
        if (advancing) {
            advancedAfterRewind |= rewindObservedAt >= 0;
            cadence = smooth(cadence, Math.max(50, interval));
            usable = true;
            lastAdvanceAt = now;
            confirmedPosition = position;
        }
        return confirmedRewind;
    }

    boolean recentlyRewound(long now) {
        return advancedAfterRewind && now - rewindObservedAt < LATE_ENDED_WINDOW_MS;
    }

    void endPass() {
        rewindRequestedAt = -1;
        rewindTimedOut = false;
        rewindObservedAt = -1;
        advancedAfterRewind = false;
        seekTarget = -1;
        interrupt();
    }

    private static long smooth(long previous, long sample) {
        return (3 * previous + sample) / 4;
    }
}
