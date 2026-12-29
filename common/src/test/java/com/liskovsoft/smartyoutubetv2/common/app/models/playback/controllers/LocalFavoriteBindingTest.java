package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import org.junit.Test;

import static org.junit.Assert.*;

public class LocalFavoriteBindingTest {
    @Test
    public void acceptsOnlyTheCurrentTrackAndBinding() {
        Video current = new Video();
        current.videoId = "track-b";
        assertTrue(PlayerUIController.isCurrentFavoriteBinding(2, 2, "track-b", current));
        assertFalse(PlayerUIController.isCurrentFavoriteBinding(2, 2, "track-a", current));
        assertFalse(PlayerUIController.isCurrentFavoriteBinding(1, 2, "track-b", current));
        assertFalse(PlayerUIController.isCurrentFavoriteBinding(2, 2, "track-b", null));
    }
}
