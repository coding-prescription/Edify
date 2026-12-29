package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import com.liskovsoft.mediaserviceinterfaces.data.SearchOptions;
import com.liskovsoft.smartyoutubetv2.common.R;
import org.junit.Test;
import static org.junit.Assert.*;

public class EdifyPhase5MenuTest {
    @Test public void onlyHiddenSearchFiltersAreNeutralized() {
        assertEquals(0, SearchPresenter.visibleType(SearchOptions.TYPE_MOVIE, true));
        assertEquals(0, SearchPresenter.visibleFeatures(SearchOptions.FEATURE_4K, true));
        assertEquals(SearchOptions.TYPE_VIDEO, SearchPresenter.visibleType(SearchOptions.TYPE_VIDEO, true));
        assertEquals(SearchOptions.TYPE_PLAYLIST, SearchPresenter.visibleType(SearchOptions.TYPE_PLAYLIST, true));
        assertEquals(SearchOptions.TYPE_CHANNEL, SearchPresenter.visibleType(SearchOptions.TYPE_CHANNEL, true));
        assertEquals(SearchOptions.TYPE_MOVIE, SearchPresenter.visibleType(SearchOptions.TYPE_MOVIE, false));
        assertEquals(SearchOptions.FEATURE_LIVE, SearchPresenter.visibleFeatures(SearchOptions.FEATURE_LIVE, false));
    }

    @Test public void likedSongsContextActionsAreOrderedAndExplicit() {
        assertArrayEquals(new int[]{R.string.edify_add_to_playlist, R.string.edify_local_likes_remove},
                BrowsePresenter.localLikesMenuActions());
    }
}
