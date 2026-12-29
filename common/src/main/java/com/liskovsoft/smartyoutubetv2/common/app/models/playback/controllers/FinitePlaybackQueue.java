package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.LocalPlaybackQueue;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** A complete playlist in server order, with a stable shuffled order for the same membership. */
final class FinitePlaybackQueue {
    private final String playlistId;
    private final LocalPlaybackQueue local;
    private final List<MediaItem> items;
    private final Set<String> songIds = new HashSet<>();
    private List<Integer> shuffled;

    FinitePlaybackQueue(String playlistId, List<MediaItem> items) {
        this.playlistId = playlistId;
        this.local = null;
        this.items = new ArrayList<>(items);
        for (MediaItem item : items) songIds.add(item.getVideoId());
    }

    FinitePlaybackQueue(LocalPlaybackQueue local) {
        this.local = local;
        playlistId = null;
        items = Collections.emptyList();
    }

    boolean isLocal() {
        return local != null;
    }

    private int size() {
        return isLocal() ? local.size() : items.size();
    }

    Video first() {
        return size() == 0 ? null : videoAt(0);
    }

    private Video videoAt(int index) {
        if (isLocal()) return local.videoAt(index);
        Video video = Video.from(items.get(index));
        video.playlistIndex = index;
        return video;
    }

    private String idAt(int index) {
        return isLocal() ? local.idAt(index) : items.get(index).getVideoId();
    }

    boolean canShuffle() {
        return (isLocal() ? local.size() : songIds.size()) > 1;
    }

    boolean containsCurrent(Video current, PlaylistInfo info) {
        return indexOf(current) >= 0
                && (isLocal() || info == null || !playlistId.equals(info.getPlaylistId())
                    || info.getSize() < 0 || info.getSize() == items.size());
    }

    int indexOf(Video video) {
        if (isLocal()) return local.positionOf(video);
        if (video == null || video.isRemote || !playlistId.equals(video.getPlaylistId())) return -1;
        int index = video.playlistInfo != null && playlistId.equals(video.playlistInfo.getPlaylistId())
                ? video.playlistInfo.getCurrentIndex() : video.playlistIndex;
        if (matchesEntry(index, video.videoId)) return index;
        if (matchesEntry(video.playlistIndex, video.videoId)) return video.playlistIndex;
        int match = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getVideoId().equals(video.videoId)) {
                if (match >= 0) return -1;
                match = i;
            }
        }
        return match;
    }

    private boolean matchesEntry(int index, String videoId) {
        return index >= 0 && index < items.size() && items.get(index).getVideoId().equals(videoId);
    }

    void startShuffle(Video current, Random random) {
        int index = indexOf(current);
        if (index < 0) return;
        shuffled = new ArrayList<>(size());
        Set<String> added = new HashSet<>();
        added.add(current.videoId);
        for (int i = 0; i < size(); i++) {
            if (added.add(idAt(i))) shuffled.add(i);
        }
        Collections.shuffle(shuffled, random);
        shuffled.add(0, index);
    }

    void clearShuffle() {
        shuffled = null;
    }

    Video adjacent(Video current, boolean previous, boolean shuffle, boolean wrap) {
        int index = indexOf(current);
        if (index < 0) return null;
        if (shuffle && shuffled == null) startShuffle(current, new Random());

        int position = shuffle ? shuffledPosition(current.videoId) : index;
        int size = shuffle ? shuffled.size() : size();
        int next = position + (previous ? -1 : 1);
        if (!wrap && (next < 0 || next >= size)) return null;
        next = (next + size) % size;
        return videoAt(shuffle ? shuffled.get(next) : next);
    }

    private int shuffledPosition(String videoId) {
        for (int i = 0; i < shuffled.size(); i++) {
            if (idAt(shuffled.get(i)).equals(videoId)) return i;
        }
        throw new IllegalStateException("Current playlist song is absent from the shuffle order");
    }
}
