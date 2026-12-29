package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.PlaylistCatalogContinuation;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import io.reactivex.Observable;

import static com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants.*;
import static org.junit.Assert.*;

public class CatalogPlaylistContinuationTest {
    @Test
    public void aMiddleSelectionUsesTheCapturedOrderAndStopsAtTheLastEntry() {
        List<PlaylistCatalogContinuation.Entry> entries = new ArrayList<>(Arrays.asList(
                PlaylistCatalogContinuation.Entry.local(8), PlaylistCatalogContinuation.Entry.local(4),
                PlaylistCatalogContinuation.Entry.local(7)));
        PlaylistCatalogContinuation plan = PlaylistCatalogContinuation.start(entries, 1, null);
        Collections.reverse(entries);
        entries.clear();
        assertEquals(4, plan.current().localId);
        assertEquals(7, plan.next().current().localId);
        assertNull(plan.next().next());
        CatalogPlaylistLoader.firstReachable(plan.next(), ignored -> {
            fail("An exhausted catalog must not request another entry");
            return Observable.empty();
        }).test().assertComplete().assertNoValues();
    }

    @Test
    public void mergeLoadsInItsCapturedSequenceAndSkipsOnlyKnownEmptyEntries() {
        PlaylistCatalogContinuation plan = PlaylistCatalogContinuation.start(Arrays.asList(
                PlaylistCatalogContinuation.Entry.local(3), PlaylistCatalogContinuation.Entry.local(9),
                account("PLaccount"), account("PLnever")), 0, 42);
        List<String> loaded = new ArrayList<>();
        Video first = new Video();
        CatalogPlaylistLoader.Result found = new CatalogPlaylistLoader.Result(first, null, false);
        CatalogPlaylistLoader.firstReachable(plan, candidate -> {
            PlaylistCatalogContinuation.Entry entry = candidate.current();
            loaded.add(entry.isLocal() ? String.valueOf(entry.localId) : entry.remoteId);
            return Observable.just(entry.isLocal() ? CatalogPlaylistLoader.Result.EMPTY : found);
        }).test().assertValue(found).assertComplete();
        assertEquals(Arrays.asList("9", "PLaccount"), loaded);
    }

    @Test
    public void anUnverifiedOrInaccessibleAccountPlaylistIsABarrier() {
        PlaylistCatalogContinuation plan = PlaylistCatalogContinuation.start(Arrays.asList(
                account("PLinitial"), account("PLblocked"), account("PLlater")), 0, 42);
        List<String> loaded = new ArrayList<>();
        CatalogPlaylistLoader.firstReachable(plan, candidate -> {
            loaded.add(candidate.current().remoteId);
            return Observable.just(CatalogPlaylistLoader.Result.BLOCKED);
        }).test().assertValue(CatalogPlaylistLoader.Result.BLOCKED).assertComplete();
        assertEquals(Collections.singletonList("PLblocked"), loaded);
        assertFalse(plan.acceptsAccount(null));
        assertFalse(plan.acceptsAccount(41));
        assertTrue(plan.acceptsAccount(42));
    }

    @Test
    public void accountSelectionOnlyBindsTracksThatBelongToTheSelectedPlaylist() {
        PlaylistCatalogContinuation plan = PlaylistCatalogContinuation.start(
                Collections.singletonList(account("PLoriginal")), 0, 42);
        Video unrelated = new Video();
        unrelated.videoId = "video";
        unrelated.playlistId = "PLother";
        plan.bindAccountTrack(unrelated);
        assertNull(unrelated.takeCatalogContinuation());
        unrelated.playlistId = "PLoriginal";
        plan.bindAccountTrack(unrelated);
        assertSame(plan, unrelated.takeCatalogContinuation());
        assertNull(unrelated.takeCatalogContinuation());
    }

    @Test
    public void onlyNaturalRepeatOffOrShuffleExhaustionCanLeaveAVerifiedPlaylist() {
        assertTrue(VideoLoaderController.mayAdvanceCatalog(true, PLAYBACK_MODE_LIST, true, true));
        assertTrue(VideoLoaderController.mayAdvanceCatalog(true, PLAYBACK_MODE_SHUFFLE, true, true));
        assertFalse(VideoLoaderController.mayAdvanceCatalog(true, PLAYBACK_MODE_ALL, true, true));
        assertFalse(VideoLoaderController.mayAdvanceCatalog(true, PLAYBACK_MODE_ONE, true, true));
        assertFalse(VideoLoaderController.mayAdvanceCatalog(false, PLAYBACK_MODE_LIST, true, true));
        assertFalse(VideoLoaderController.mayAdvanceCatalog(true, PLAYBACK_MODE_LIST, false, true));
        assertFalse(VideoLoaderController.mayAdvanceCatalog(true, PLAYBACK_MODE_LIST, true, false));
    }

    @Test
    public void cancellationReplacementAndResumedPlaybackInvalidateADeferredResult() {
        Object owner = new Object();
        Video track = new Video();
        assertTrue(VideoLoaderController.acceptsCatalogCallback(8, 8, owner, owner, track, track, true, false));
        assertFalse(VideoLoaderController.acceptsCatalogCallback(8, 9, owner, owner, track, track, true, false));
        assertFalse(VideoLoaderController.acceptsCatalogCallback(8, 8, owner, new Object(), track, track, true, false));
        assertFalse(VideoLoaderController.acceptsCatalogCallback(8, 8, owner, owner, track, new Video(), true, false));
        assertFalse(VideoLoaderController.acceptsCatalogCallback(8, 8, owner, owner, track, track, false, false));
        assertFalse(VideoLoaderController.acceptsCatalogCallback(8, 8, owner, owner, track, track, true, true));
    }

    private static PlaylistCatalogContinuation.Entry account(String id) {
        Video card = new Video();
        card.playlistId = id;
        return PlaylistCatalogContinuation.Entry.account(card);
    }
}
