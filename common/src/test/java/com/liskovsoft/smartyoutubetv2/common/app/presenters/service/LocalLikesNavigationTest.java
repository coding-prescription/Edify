package com.liskovsoft.smartyoutubetv2.common.app.presenters.service;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class LocalLikesNavigationTest {
    @Test
    public void existingPinsKeepTheirOrderAndMigrationDoesNotDuplicateLikes() {
        Video home = section(MediaGroup.TYPE_HOME);
        Video settings = section(MediaGroup.TYPE_SETTINGS);
        Video playlist = new Video();
        playlist.playlistId = "saved";
        List<Video> pins = new ArrayList<>(Arrays.asList(playlist, home, settings));
        SidebarService.addLocalLikesSection(pins);
        SidebarService.addLocalLikesSection(pins);
        assertSame(playlist, pins.get(0));
        assertSame(home, pins.get(1));
        assertEquals(BrowseSection.ID_LOCAL_LIKES, pins.get(2).sectionId);
        assertSame(settings, pins.get(3));
        assertEquals(4, pins.size());
    }

    @Test
    public void migrationDoesNotRestoreAnIntentionallyHiddenHome() {
        Video settings = section(MediaGroup.TYPE_SETTINGS);
        List<Video> pins = new ArrayList<>(Arrays.asList(settings));
        SidebarService.addLocalLikesSection(pins);
        assertEquals(2, pins.size());
        assertEquals(BrowseSection.ID_LOCAL_LIKES, pins.get(0).sectionId);
        assertSame(settings, pins.get(1));
    }

    private static Video section(int id) {
        Video video = new Video();
        video.sectionId = id;
        return video;
    }
}
