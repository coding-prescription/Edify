package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.youtubeapi.service.data.YouTubeMediaItemMetadata;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Proxy;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class PlaybackMetadataTest {
    @Test
    public void acceptsValidTitlesIncludingOk() {
        Video video = video("song");

        video.sync(metadata("Refreshed title"));
        assertEquals("Refreshed title", video.getTitleFull());

        video.sync(metadata("OK"));
        assertEquals("OK", video.getTitleFull());
    }

    @Test
    public void keepsLastTitleWhenRefreshHasNoTitle() {
        Video video = video("song");
        video.sync(metadata(null));
        assertEquals("Queue title", video.getTitleFull());

        video.sync(metadata("Song title"));
        video.sync((YouTubeMediaItemMetadata) null);
        video.sync(metadata(null));
        video.sync(metadata(""));
        video.sync(metadata("   "));
        assertEquals("Song title", video.getTitleFull());
    }

    @Test
    public void formatReasonDoesNotReplaceTitleEvenOnFailure() {
        Video video = video("song");
        video.sync(metadata("Song title"));

        video.sync(format(null, false));
        assertEquals("Song title", video.getTitleFull());
        video.sync(format("OK", false));
        assertEquals("Song title", video.getTitleFull());
        video.sync(format("Video unavailable", true));
        assertTrue(video.isUnplayable);
        assertEquals("Song title", video.getTitleFull());

        video.setPlaybackError("Video unavailable");
        video.sync(metadata("Updated song title"));
        assertEquals("Video unavailable", video.getPlaybackTitle());
        assertEquals("Updated song title", video.getTitleFull());
    }

    @Test
    public void rejectsCallbacksFromPreviousVideoOrReleasedLoad() {
        Video first = video("first");
        Video second = video("second");
        PlaybackMetadataRequest request = new PlaybackMetadataRequest("watchNext");
        long firstLoad = request.start();

        assertFalse(request.accepts(firstLoad, first, second));
        request.invalidate();
        assertFalse(request.accepts(firstLoad, first, first));

        long secondLoad = request.start();
        assertFalse(request.accepts(firstLoad, first, first));
        assertTrue(request.accepts(secondLoad, second, second));
    }

    @Test
    public void recoverySupersedesBothRequestsForTheSameVideoAndKeepsItsTitle() {
        Video video = video("song");
        video.sync(metadata("Song title"));
        video.setPlaybackError("Stream unavailable");

        PlaybackMetadataRequest player = new PlaybackMetadataRequest("player");
        PlaybackMetadataRequest watchNext = new PlaybackMetadataRequest("watchNext");
        long oldFormat = player.start();
        long oldMetadata = watchNext.start();

        player.invalidate();
        watchNext.invalidate();
        video.setPlaybackError(null);
        long newFormat = player.start();

        assertFalse(player.accepts(oldFormat, video, video));
        assertFalse(watchNext.accepts(oldMetadata, video, video));
        assertTrue(player.accepts(newFormat, video, video));
        video.sync(format("OK", false));

        long newMetadata = watchNext.start();
        assertFalse(watchNext.accepts(oldMetadata, video, video));
        assertTrue(watchNext.accepts(newMetadata, video, video));
        video.sync(metadata(null));

        assertEquals("Song title", video.getPlaybackTitle());
        assertEquals("Song title", video.getTitleFull());
    }

    private static Video video(String id) {
        Video video = new Video();
        video.videoId = id;
        video.title = "Queue title";
        return video;
    }

    private static YouTubeMediaItemMetadata metadata(String title) {
        YouTubeMediaItemMetadata metadata = new YouTubeMediaItemMetadata();
        metadata.setTitle(title);
        return metadata;
    }

    private static MediaItemFormatInfo format(String reason, boolean unplayable) {
        return (MediaItemFormatInfo) Proxy.newProxyInstance(
                MediaItemFormatInfo.class.getClassLoader(),
                new Class<?>[]{MediaItemFormatInfo.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getPlayabilityReason":
                            return reason;
                        case "getDescription":
                            return null;
                        case "isUnplayable":
                            return unplayable;
                        case "isLive":
                            return false;
                        case "getVolumeLevel":
                            return 1.0f;
                        default:
                            throw new AssertionError(method.getName());
                    }
                });
    }
}
