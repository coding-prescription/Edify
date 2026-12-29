package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SimpleMediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants;
import com.liskovsoft.youtubeapi.service.data.YouTubeMediaGroup;
import com.liskovsoft.youtubeapi.service.data.YouTubeMediaItemMetadata;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FinitePlaybackQueueTest {
    @Test
    public void repeatAllWrapsBothEdgesAndOffStopsAtTheEnds() {
        Video first = video("a", "PLabc", 0);
        Video last = video("c", "PLabc", 2);
        FinitePlaybackQueue queue = load(metadata("PLabc", 3, "a", "b", "c"));
        assertNotNull(queue);

        assertNull(queue.adjacent(last, false, false, false));
        assertNull(queue.adjacent(first, true, false, false));
        assertEquals("a", queue.adjacent(last, false, false, true).videoId);
        assertEquals("c", queue.adjacent(first, true, false, true).videoId);
    }

    @Test
    public void shuffleVisitsEveryItemAndPreviousUsesTheSameOrderAfterReload() {
        Video first = video("b", "PLabc", 1);
        YouTubeMediaItemMetadata metadata = metadata("PLabc", 4, "a", "b", "c", "d");
        FinitePlaybackQueue queue = load(metadata);
        queue.startShuffle(first, new Random(7));

        Set<String> visited = new HashSet<>();
        Video current = first;
        visited.add(current.videoId);
        for (int i = 1; i < 4; i++) {
            Video next = queue.adjacent(current, false, true, false);
            assertNotNull(next);
            assertTrue(visited.add(next.videoId));
            Video reloaded = video(next.videoId, next.playlistId, next.playlistIndex);
            assertEquals(current.videoId, queue.adjacent(reloaded, true, true, false).videoId);
            current = reloaded;
        }
        assertNull(queue.adjacent(current, false, true, false));
        assertEquals("b", queue.adjacent(current, false, true, true).videoId);
    }

    @Test
    public void findsCompleteReloadOnlyPlaylistAfterAnotherRow() {
        MediaGroup unrelated = row("RDmix", null, false, "x");
        MediaGroup selected = row("PLabc", null, true, "a", "b");
        FinitePlaybackQueue queue = load(metadata("PLabc", 2, 0, unrelated, selected));
        assertNotNull(queue);
        assertEquals("b", queue.adjacent(video("a", "PLabc", 0), false, false, false).videoId);
    }

    @Test
    public void reseedsAndFollowsPagesFromTheStart() {
        FinitePlaybackQueue queue = FinitePlaylistLoader.load("PLabc",
                metadata("PLabc", 4, 2, row("PLabc", "wrong-window", false, "c", "d")),
                new FinitePlaylistLoader.Source() {
                    @Override public MediaItemMetadata fromStart() {
                        return metadata("PLabc", 4, 0, row("PLabc", "page-2", false, "a", "b"));
                    }

                    @Override public MediaGroup nextPage(MediaGroup page) {
                        assertEquals("page-2", page.getForwardPageKey());
                        return row("PLabc", null, true, "c", "d");
                    }
                }, () -> false, message -> {});
        assertNotNull(queue);
        assertEquals("c", queue.adjacent(video("b", "PLabc", 1), false, false, false).videoId);
    }

    @Test
    public void rejectsMissingConflictingAndRepeatedPages() {
        assertNull(load(metadata("PLabc", 4, "a", "b")));
        assertNull(load(metadata("PLwrong", 2, "a", "b")));
        MediaItemMetadata initial = metadata("PLabc", 4, 0, row("PLabc", "page-2", false, "a", "b"));
        assertNull(loadNext(initial, null));
        assertNull(loadNext(initial, row("PLwrong", null, false, "c", "d")));
        assertNull(loadNext(initial, row("PLabc", "page-2", false, "c")));
        assertNull(loadNext(initial, row("PLabc", null, false, "c")));
    }

    @Test
    public void requestFailureIsRejectedWithoutLeakingItsMessage() {
        List<String> diagnostics = new ArrayList<>();
        MediaItemMetadata initial = metadata("PLabc", 3, 0, row("PLabc", "private-cursor", false, "a", "b"));
        assertNull(FinitePlaylistLoader.load("PLabc", initial, new FinitePlaylistLoader.Source() {
            @Override public MediaItemMetadata fromStart() { throw new AssertionError("already at start"); }
            @Override public MediaGroup nextPage(MediaGroup page) { throw new IllegalStateException("private-response"); }
        }, () -> false, diagnostics::add));
        assertTrue(diagnostics.get(diagnostics.size() - 1).contains("reason=page_request_failed"));
        assertFalse(diagnostics.toString().contains("private-"));
    }

    @Test
    public void acceptsUnknownCountOnlyWithVerifiedStartAndEnd() {
        assertNotNull(load(metadata("PLabc", -1, 0, row("PLabc", null, true, "a", "b"))));
        assertNull(load(metadata("PLabc", -1, 1, row("PLabc", null, true, "a", "b"))));
    }

    @Test
    public void duplicatePlaylistEntriesPlayOnlyOnceInAShuffleCycle() {
        FinitePlaybackQueue queue = load(metadata("PLabc", 4, "a", "b", "a", "c"));
        Video first = video("a", "PLabc", 2);
        queue.startShuffle(first, new Random(7));

        Video second = queue.adjacent(first, false, true, false);
        Video third = queue.adjacent(second, false, true, false);
        assertEquals(3, new HashSet<>(Arrays.asList(first.videoId, second.videoId, third.videoId)).size());
        assertNull(queue.adjacent(third, false, true, false));
        assertEquals("a", queue.adjacent(third, false, true, true).videoId);
        assertEquals("a", queue.adjacent(second, true, true, false).videoId);
    }

    @Test
    public void returningToAPlaylistDoesNotAcceptAStaleResult() {
        FinitePlaylistLoader.Request old = new FinitePlaylistLoader.Request("PLabc");
        FinitePlaylistLoader.Request other = new FinitePlaylistLoader.Request("PLother");
        FinitePlaylistLoader.Request current = new FinitePlaylistLoader.Request("PLabc");
        assertFalse(old.isCurrent(other, "PLother"));
        assertFalse(old.isCurrent(current, "PLabc"));
        assertFalse(current.isCurrent(current, "PLother"));
        assertTrue(current.isCurrent(current, "PLabc"));
    }

    @Test
    public void repeatCyclesThroughAllOnlyForCompletePlaylists() {
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL,
                VideoLoaderController.nextSessionPlaybackMode(PlayerConstants.PLAYBACK_MODE_LIST, true));
        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE,
                VideoLoaderController.nextSessionPlaybackMode(PlayerConstants.PLAYBACK_MODE_ALL, true));
        assertEquals(PlayerConstants.PLAYBACK_MODE_LIST,
                VideoLoaderController.nextSessionPlaybackMode(PlayerConstants.PLAYBACK_MODE_ONE, true));

        assertEquals(VideoLoaderController.QUEUE_REPEAT_OFF,
                VideoLoaderController.sessionRepeatMode(PlayerConstants.PLAYBACK_MODE_ALL, false));
        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE,
                VideoLoaderController.nextSessionPlaybackMode(PlayerConstants.PLAYBACK_MODE_ALL, false));
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL,
                VideoLoaderController.nextSessionPlaybackMode(PlayerConstants.PLAYBACK_MODE_ONE, false));
    }

    private static Video video(String id, String playlist, int index) {
        Video video = new Video();
        video.videoId = id;
        video.playlistId = playlist;
        video.playlistIndex = index;
        return video;
    }

    private static FinitePlaybackQueue load(MediaItemMetadata metadata) {
        return loadNext(metadata, null);
    }

    private static FinitePlaybackQueue loadNext(MediaItemMetadata metadata, MediaGroup nextPage) {
        return FinitePlaylistLoader.load("PLabc", metadata, new FinitePlaylistLoader.Source() {
            @Override public MediaItemMetadata fromStart() { return null; }
            @Override public MediaGroup nextPage(MediaGroup page) { return nextPage; }
        }, () -> false, message -> {});
    }

    private static YouTubeMediaItemMetadata metadata(String playlist, int size, String... ids) {
        return metadata(playlist, size, 0, row(playlist, null, false, ids));
    }

    private static YouTubeMediaItemMetadata metadata(String playlist, int size, int index, MediaGroup... rows) {
        YouTubeMediaItemMetadata metadata = new YouTubeMediaItemMetadata();
        metadata.setVideoId(index == 2 ? "c" : "a");
        metadata.setSuggestions(Arrays.asList(rows));
        metadata.setPlaylistInfo((PlaylistInfo) Proxy.newProxyInstance(PlaylistInfo.class.getClassLoader(),
                new Class<?>[]{PlaylistInfo.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getPlaylistId": return playlist;
                        case "getSize": return size;
                        case "getCurrentIndex": return index;
                        default: throw new AssertionError(method.getName());
                    }
                }));
        return metadata;
    }

    private static MediaGroup row(String playlist, String forward, boolean reload, String... ids) {
        List<MediaItem> entries = new ArrayList<>();
        for (int i = 0; i < ids.length; i++) entries.add(SimpleMediaItem.from(video(ids[i], playlist, i)));
        return new YouTubeMediaGroup(MediaGroup.TYPE_SUGGESTIONS) {
            @Override public List<MediaItem> getMediaItems() { return entries; }
            @Override public String getNextPageKey() { return reload ? "reload" : forward; }
            @Override public String getForwardPageKey() { return forward; }
            @Override public boolean hasReloadContinuation() { return reload; }
        };
    }
}
