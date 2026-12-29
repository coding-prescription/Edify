package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import org.junit.Test;
import static org.junit.Assert.*;

public class EdifyTabOrderTest {
    private static final int[] DEFAULT = {-1, 10, 11, 12, 13, -2};

    @Test public void searchCanMoveAndSavedOrderRoundTripsByDestinationId() {
        EdifyTabOrder order = new EdifyTabOrder(null, DEFAULT);
        assertFalse(order.canMove(-1, -1, null));
        assertTrue(order.move(-1, 1, null));
        assertFalse(order.canMove(-2, 1, null));
        EdifyTabOrder restored = new EdifyTabOrder(order.serialize(), DEFAULT);
        assertEquals(10, restored.at(0));
        assertEquals(-1, restored.at(1));
        assertEquals(12, restored.at(3));
    }

    @Test public void tikTokPlaylistSlotMovesOnePlaceAndRestoresBySharedId() {
        int slot = com.liskovsoft.mediaserviceinterfaces.data.MediaGroup.TYPE_USER_PLAYLISTS;
        int[] ids = new int[EdifyHorizontalNavigation.tabCount()];
        for (int i = 0; i < ids.length; i++) ids[i] = EdifyHorizontalNavigation.sectionAt(i);
        EdifyTabOrder order = new EdifyTabOrder(null, ids);
        assertFalse(order.move(slot, 1, null));
        assertTrue(order.move(slot, -1, null));
        EdifyTabOrder restored = new EdifyTabOrder(order.serialize(), ids);
        assertEquals(slot, restored.at(ids.length - 2));
        assertTrue(restored.move(slot, 1, null));
        assertEquals(slot, restored.at(ids.length - 1));
    }

    @Test public void removingSettingsRetainsRelativeSavedOrder() {
        int[] current = {-1, 10, 11, 12};
        EdifyTabOrder migrated = new EdifyTabOrder("12,13,10,-1,11", current);
        assertEquals("12,10,-1,11", migrated.serialize());
        assertFalse(migrated.move(13, 1, null));
        assertEquals("12,10,-1,11", new EdifyTabOrder(migrated.serialize(), current).serialize());
    }

    @Test public void hiddenOverflowIsSkippedAndMalformedPreferencesKeepEveryTab() {
        EdifyTabOrder order = new EdifyTabOrder("-1,-2,10,10,unknown,999", DEFAULT);
        assertTrue(order.move(-1, 1, -2));
        assertEquals(10, order.at(0));
        assertEquals(-2, order.at(1));
        assertEquals(-1, order.at(2));
        assertFalse(order.canMove(13, 1, -2));
    }
}
