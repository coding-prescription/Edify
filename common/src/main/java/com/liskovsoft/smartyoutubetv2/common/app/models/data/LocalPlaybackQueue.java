package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An ordered, in-memory snapshot of a local collection. Its identity never enters YouTube requests. */
public final class LocalPlaybackQueue {
    private final boolean shuffleOnStart;
    private final Object identity = new Object();
    private final List<Video> entries = new ArrayList<>();
    private final Map<String, Integer> positions = new HashMap<>();

    public LocalPlaybackQueue(List<Video> orderedSongs) {
        this(orderedSongs, false);
    }

    public LocalPlaybackQueue(List<Video> orderedSongs, boolean shuffleOnStart) {
        this.shuffleOnStart = shuffleOnStart;
        for (Video song : orderedSongs) {
            if (song == null || song.videoId == null || song.videoId.isEmpty() || positions.containsKey(song.videoId)) {
                continue;
            }
            positions.put(song.videoId, entries.size());
            entries.add(copySong(song));
        }
    }

    public Video start(String videoId) {
        Integer index = positions.get(videoId);
        if (index == null) return null;
        Video video = videoAt(index);
        video.localQueueStart = this;
        return video;
    }

    public boolean shouldShuffleOnStart() {
        return shuffleOnStart;
    }

    public int size() {
        return entries.size();
    }

    public String idAt(int index) {
        return entries.get(index).videoId;
    }

    public int positionOf(Video video) {
        if (video == null || video.isRemote || video.localQueueIdentity != identity) return -1;
        Integer index = positions.get(video.videoId);
        return index == null ? -1 : index;
    }

    public Video videoAt(int index) {
        Video video = copySong(entries.get(index));
        video.localQueueIdentity = identity;
        return video;
    }

    private static Video copySong(Video song) {
        return Video.fromLocalFavorite(song.videoId, song.title, song.author, song.cardImageUrl, song.getDurationMs());
    }
}
