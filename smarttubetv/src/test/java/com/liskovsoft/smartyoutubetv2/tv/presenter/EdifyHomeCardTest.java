package com.liskovsoft.smartyoutubetv2.tv.presenter;

import org.junit.Test;

import static org.junit.Assert.*;

public class EdifyHomeCardTest {
    @Test public void measuredGutterContainsTheEntireGlowAtMaximumScale() {
        for (float density : new float[]{1f, 1.5f, 2f}) {
            for (int size : new int[]{140, 240, 420}) {
                double required = (size + 14 * density) * 1.03 / 2 - size / 2.0;
                assertTrue(EdifyHomeCardPresenter.focusGutter(size, density) >= required);
            }
        }
    }

    @Test public void durationUsesValidMetadataAndSkipsContainers() {
        assertEquals("3:05", EdifyHomeCardPresenter.durationBadge(null, 185000, true));
        assertEquals("1:02:03", EdifyHomeCardPresenter.durationBadge(null, 3723000, true));
        assertEquals("4:20", EdifyHomeCardPresenter.durationBadge("4:20", 0, true));
        assertNull(EdifyHomeCardPresenter.durationBadge("4:20", 260000, false));
        assertNull(EdifyHomeCardPresenter.durationBadge("20 videos", 0, true));
        assertNull(EdifyHomeCardPresenter.durationBadge("8:90", 0, true));
    }

    @Test public void artWidthLeavesAVisiblePortionOfTheFifthCard() {
        for (int viewport : new int[]{720, 960, 1920}) {
            int width = EdifyHomeCardPresenter.cardWidth(viewport, 16, 24);
            assertTrue(24 + 4 * width + 4 * 16 < viewport);
            assertTrue(24 + 5 * width + 4 * 16 > viewport);
        }
    }
}
