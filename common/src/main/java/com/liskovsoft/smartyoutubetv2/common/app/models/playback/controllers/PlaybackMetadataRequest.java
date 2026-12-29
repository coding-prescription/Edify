package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.util.concurrent.atomic.AtomicLong;

/** Tracks Rx requests whose callbacks are delivered on the playback UI thread. */
final class PlaybackMetadataRequest {
    private static final String TAG = "EdifyMetadata";
    private static final AtomicLong NEXT_REQUEST = new AtomicLong();

    private final String source;
    private long activeRequest;

    PlaybackMetadataRequest(String source) {
        this.source = source;
    }

    long start() {
        activeRequest = NEXT_REQUEST.incrementAndGet();
        log(activeRequest, "requested");
        return activeRequest;
    }

    void invalidate() {
        activeRequest = 0;
    }

    boolean accepts(long request, Video requestedVideo, Video activeVideo) {
        if (request == activeRequest && requestedVideo == activeVideo) {
            return true;
        }
        log(request, "droppedStale");
        return false;
    }

    void log(long request, String event) {
        Log.i(TAG, "source=%s request=%d %s", source, request, event);
    }
}
