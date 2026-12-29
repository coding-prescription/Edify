package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.view.KeyEvent;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.LocalLikesFragment.HorizontalTarget.*;
import static org.junit.Assert.*;

public class LocalLikesSelectionTest {
    @Test
    public void followsVideoIdentityAcrossSortAndClampsPositionAfterRemoval() {
        Video a = Video.fromLocalFavorite("a", "Same", null, null, -1);
        Video b = Video.fromLocalFavorite("b", "Same", null, null, -1);
        assertEquals(1, LocalLikesFragment.selectionAfterRefresh(Arrays.asList(b, a), "a", 0));
        assertEquals(0, LocalLikesFragment.selectionAfterRefresh(Collections.singletonList(b), "a", 1));
        assertEquals(-1, LocalLikesFragment.selectionAfterRefresh(Collections.emptyList(), "a", 0));
    }

    @Test
    public void measuredContentUsesEqualMargins() {
        assertEquals(50, LocalLikesFragment.rowSideInset(1000));
        assertEquals(26, LocalLikesFragment.rowSideInset(520));
    }

    @Test
    public void navigationAndSortDownUseFirstDisplayPositionOrEmptyFallback() {
        assertEquals(0, LocalLikesFragment.entryPosition(50));
        assertEquals(0, LocalLikesFragment.entryPosition(1));
        assertEquals(-1, LocalLikesFragment.entryPosition(0));
    }

    @Test
    public void horizontalNavigationStaysOnTheSameSongAndHeart() {
        assertEquals(HEART, LocalLikesFragment.horizontalTarget(KeyEvent.KEYCODE_DPAD_RIGHT, true, false));
        assertEquals(SONG, LocalLikesFragment.horizontalTarget(KeyEvent.KEYCODE_DPAD_LEFT, false, true));
        assertEquals(STOP, LocalLikesFragment.horizontalTarget(KeyEvent.KEYCODE_DPAD_RIGHT, false, true));
        assertEquals(COLLECTION, LocalLikesFragment.horizontalTarget(KeyEvent.KEYCODE_DPAD_LEFT, true, false));
        assertEquals(DEFAULT, LocalLikesFragment.horizontalTarget(KeyEvent.KEYCODE_DPAD_UP, true, false));
    }

    @Test
    public void sortReturnsToTheOriginAfterReorderingAndToFirstAfterDialogConsumption() {
        String[] reordered = {"last", "first", "origin", "next"};
        assertEquals(2, LocalLikesFragment.sortReturnPosition(reordered.length, i -> reordered[i], "origin", 1));
        assertEquals(0, LocalLikesFragment.sortReturnPosition(reordered.length, i -> reordered[i], null, 2));
        assertEquals(3, LocalLikesFragment.sortReturnPosition(reordered.length, i -> reordered[i], "removed", 4));
        assertEquals(-1, LocalLikesFragment.sortReturnPosition(0, i -> null, "removed", 4));
    }

    @Test
    public void collectionRoutesStayBetweenControlsTracksAndTheActiveTab() {
        LocalLikesFragment.Control play = LocalLikesFragment.Control.PLAY;
        LocalLikesFragment.Control shuffle = LocalLikesFragment.Control.SHUFFLE;
        LocalLikesFragment.Control sort = LocalLikesFragment.Control.SORT;
        LocalLikesFragment.Control search = LocalLikesFragment.Control.SEARCH;
        LocalLikesFragment.Control track = LocalLikesFragment.Control.TRACK;
        LocalLikesFragment.Control header = LocalLikesFragment.Control.HEADER;
        assertEquals(shuffle, LocalLikesFragment.controlTarget(play, KeyEvent.KEYCODE_DPAD_RIGHT, false));
        assertEquals(play, LocalLikesFragment.controlTarget(shuffle, KeyEvent.KEYCODE_DPAD_LEFT, false));
        assertEquals(track, LocalLikesFragment.controlTarget(shuffle, KeyEvent.KEYCODE_DPAD_RIGHT, false));
        assertEquals(sort, LocalLikesFragment.controlTarget(play, KeyEvent.KEYCODE_DPAD_DOWN, false));
        assertEquals(sort, LocalLikesFragment.controlTarget(shuffle, KeyEvent.KEYCODE_DPAD_DOWN, false));
        assertEquals(track, LocalLikesFragment.controlTarget(sort, KeyEvent.KEYCODE_DPAD_RIGHT, false));
        assertEquals(play, LocalLikesFragment.controlTarget(sort, KeyEvent.KEYCODE_DPAD_UP, false));
        assertEquals(header, LocalLikesFragment.controlTarget(play, KeyEvent.KEYCODE_DPAD_UP, false));
        assertEquals(header, LocalLikesFragment.controlTarget(shuffle, KeyEvent.KEYCODE_DPAD_UP, false));
        assertEquals(header, LocalLikesFragment.controlTarget(sort, KeyEvent.KEYCODE_DPAD_UP, true));
        assertEquals(search, LocalLikesFragment.controlTarget(sort, KeyEvent.KEYCODE_DPAD_RIGHT, true));
        assertEquals(sort, LocalLikesFragment.controlTarget(search, KeyEvent.KEYCODE_DPAD_UP, true));
    }

    @Test
    public void coverUsesMeasuredWidthAndHeightAndIndicatorRequiresExactIdentity() {
        assertEquals(235, LocalLikesFragment.coverSize(248, 440, 165, 235));
        assertEquals(155, LocalLikesFragment.coverSize(210, 320, 165, 235));
        assertEquals(0, LocalLikesFragment.coverSize(210, 120, 165, 235));
        assertTrue(LocalLikesFragment.identifiesActiveTrack("playing", "playing"));
        assertFalse(LocalLikesFragment.identifiesActiveTrack("playing", "focused"));
        assertFalse(LocalLikesFragment.identifiesActiveTrack(null, "playing"));
    }

    @Test
    public void accountRowsFollowTheLocalCatalogInMergeMode() {
        assertEquals(0, MultipleRowsFragment.contentRowIndex(0, false));
        assertEquals(1, MultipleRowsFragment.contentRowIndex(0, true));
        assertEquals(3, MultipleRowsFragment.contentRowIndex(2, true));
        assertEquals(-1, MultipleRowsFragment.contentRowIndex(-1, true));
    }

    @Test
    public void aHeldOkIsDispatchedAsLongPressOnlyOnRelease() {
        assertFalse(LocalLikesFragment.isLongPress(499, 500));
        assertTrue(LocalLikesFragment.isLongPress(500, 500));
        assertTrue(LocalLikesFragment.isLongPress(900, 500));
    }

    @Test
    public void onlyAnUncanceledReleaseOnTheSameBoundHeartRemovesASong() {
        Object heart = new Object();
        assertTrue(LocalLikesFragment.shouldRemoveOnRelease(heart, "a", heart, "a", false));
        assertFalse(LocalLikesFragment.shouldRemoveOnRelease(null, null, heart, "a", false));
        assertFalse(LocalLikesFragment.shouldRemoveOnRelease(heart, "a", heart, "b", false));
        assertFalse(LocalLikesFragment.shouldRemoveOnRelease(heart, "a", new Object(), "a", false));
        assertFalse(LocalLikesFragment.shouldRemoveOnRelease(heart, "a", heart, "a", true));
    }
}
