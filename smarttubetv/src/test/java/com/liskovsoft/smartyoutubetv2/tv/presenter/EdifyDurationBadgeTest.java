package com.liskovsoft.smartyoutubetv2.tv.presenter;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class EdifyDurationBadgeTest {
    @Test public void formatsKnownDurationsAndPreservesExistingStatus() {
        assertEquals("1:01", VideoCardPresenter.durationBadge(null, 61000, true));
        assertEquals("1:01:01", VideoCardPresenter.durationBadge(null, 3661000, true));
        assertEquals("4:10", VideoCardPresenter.durationBadge("4:10", 4000, true));
        assertEquals("Upcoming", VideoCardPresenter.durationBadge("Upcoming", 4000, false));
        assertNull(VideoCardPresenter.durationBadge(null, -1, true));
    }
}
