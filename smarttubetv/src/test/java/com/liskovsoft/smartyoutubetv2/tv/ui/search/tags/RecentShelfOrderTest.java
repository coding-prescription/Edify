package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

public class RecentShelfOrderTest {
    @Test public void cardsRetainTheirFootprintAndSingleLineLabels() throws Exception {
        Path path = Paths.get("src/main/res/layout/edify_recent_search_card.xml");
        if (!Files.exists(path)) path = Paths.get("smarttubetv").resolve(path);
        Element card = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile()).getDocumentElement();
        assertFalse(card.hasAttribute("android:background"));
        assertEquals("122dp", card.getAttribute("android:layout_height"));
        Element thumbnailDock = (Element) card.getElementsByTagName("FrameLayout").item(0);
        assertEquals("160dp", thumbnailDock.getAttribute("android:layout_width"));
        assertEquals("90dp", thumbnailDock.getAttribute("android:layout_height"));
        Element clear = (Element) card.getElementsByTagName("ImageView").item(1);
        assertEquals("60dp", clear.getAttribute("android:layout_height"));
        assertEquals("center", clear.getAttribute("android:layout_gravity"));
        NodeList text = card.getElementsByTagName("TextView");
        Element title = (Element) text.item(0);
        assertFalse(title.hasAttribute("android:background"));
        assertTrue(title.hasAttribute("android:shadowRadius"));
        assertEquals("bold", title.getAttribute("android:textStyle"));
        assertEquals("6dp", title.getAttribute("android:paddingStart"));
        assertEquals("6dp", title.getAttribute("android:paddingEnd"));
        assertEquals("1", title.getAttribute("android:maxLines"));
        assertEquals("end", title.getAttribute("android:ellipsize"));
    }

    @Test public void shortShelvesClampAtEachEndAndLeftFromClearGoesToVideo() {
        assertEquals(1, RecentShelfOrder.next(2, -1, 3, false));
        assertEquals(2, RecentShelfOrder.next(2, 1, 3, false));
        assertEquals(0, RecentShelfOrder.next(0, -1, 3, false));
        assertEquals(-1, RecentShelfOrder.next(0, 1, 0, false));
    }

    @Test public void heldRightStopsAtLastRealItem() {
        int pos = 0;
        for (int i = 1; i < 500; i++) {
            pos = RecentShelfOrder.next(pos, 1, 7, false);
            assertEquals(Math.min(i, 6), pos);
        }
    }

    @Test public void overflowingShelfCyclesThroughEveryIdentityInBothDirections() {
        int count = 13;
        assertTrue(RecentShelfOrder.loops(count, 164, 12, 960));
        assertFalse(RecentShelfOrder.loops(3, 164, 12, 960));
        for (int step : new int[]{-1, 1}) {
            int pos = RecentShelfOrder.anchor(0, count, true);
            for (int i = 1; i <= 500; i++) {
                pos = RecentShelfOrder.next(pos, step, count, true);
                assertEquals(Math.floorMod(i * step, count), pos % count);
            }
        }
    }

    @Test public void singletonIsStationaryInEitherDirection() {
        assertEquals(0, RecentShelfOrder.next(0, -1, 1, false));
        assertEquals(0, RecentShelfOrder.next(0, 1, 1, false));
    }
}
