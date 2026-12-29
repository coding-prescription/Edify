package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import org.junit.Test;

import static org.junit.Assert.*;

public class EdifyLocalFavoriteMenuTest {
    @Test
    public void playableEntriesMayBelongToAPlaylistButContainersAndNonPlayableItemsAreExcluded() {
        Video video = new Video();
        video.videoId = "track";
        video.playlistId = "playlist";
        video.itemType = MediaItem.TYPE_VIDEO;
        assertTrue(VideoMenuPresenter.isLocalFavoriteCandidate(video));
        video.itemType = MediaItem.TYPE_MUSIC;
        assertTrue(VideoMenuPresenter.isLocalFavoriteCandidate(video));
        video.isUpcoming = true;
        assertFalse(VideoMenuPresenter.isLocalFavoriteCandidate(video));
        video.isUpcoming = false;
        video.isUnplayable = true;
        assertFalse(VideoMenuPresenter.isLocalFavoriteCandidate(video));
        video.isUnplayable = false;
        video.itemType = MediaItem.TYPE_CHANNEL;
        assertFalse(VideoMenuPresenter.isLocalFavoriteCandidate(video));
        video.itemType = MediaItem.TYPE_PLAYLIST;
        assertFalse(VideoMenuPresenter.isLocalFavoriteCandidate(video));
        video.itemType = MediaItem.TYPE_VIDEO;
        video.videoId = null;
        assertFalse(VideoMenuPresenter.isLocalFavoriteCandidate(video));
    }

    @Test
    public void playlistSpecificActionsDistinguishContainersFromPlayableTracks() {
        Video video = new Video();
        video.playlistId = "playlist";
        assertTrue(BaseMenuPresenter.isPlaylistMenuItem(video));
        video.videoId = "track";
        video.itemType = MediaItem.TYPE_VIDEO;
        assertFalse(BaseMenuPresenter.isPlaylistMenuItem(video));
        video.itemType = MediaItem.TYPE_PLAYLIST;
        assertTrue(BaseMenuPresenter.isPlaylistMenuItem(video));
    }

    @Test
    public void committedMembershipDeterminesAddOrRemoveLabel() {
        assertEquals(R.string.edify_context_add_local_like, VideoMenuPresenter.localFavoriteLabel(false));
        assertEquals(R.string.edify_local_likes_remove, VideoMenuPresenter.localFavoriteLabel(true));
    }
}
