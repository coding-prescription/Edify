package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import com.liskovsoft.smartyoutubetv2.common.app.models.favorites.LocalPlaylists;
import org.junit.Test;
import org.w3c.dom.Element;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.xml.parsers.DocumentBuilderFactory;
import static org.junit.Assert.*;

public class EdifyPlaylistLayoutTest {
    @Test public void holdThresholdIsOneSecondOnAMonotonicClock() {
        assertFalse(EdifyPlaylistGalleryCard.reachedThreshold(4000, 4999));
        assertTrue(EdifyPlaylistGalleryCard.reachedThreshold(4000, 5000));
        assertTrue(EdifyPlaylistGalleryCard.reachedThreshold(4000, 7000));
    }

    @Test public void recentArtworkAndClearCardShareOneForegroundOutline() throws Exception {
        Element card = read("layout/edify_recent_search_card.xml");
        Element dock = (Element) card.getElementsByTagName("FrameLayout").item(0);
        assertFalse(card.hasAttribute("android:foreground"));
        assertEquals("@drawable/edify_recent_card_foreground", dock.getAttribute("android:foreground"));
        assertEquals("true", dock.getAttribute("android:duplicateParentState"));
        Element outline = read("drawable/edify_recent_card_foreground.xml");
        org.w3c.dom.NodeList strokes = outline.getElementsByTagName("stroke");
        assertEquals("2dp", ((Element) strokes.item(0)).getAttribute("android:width"));
        assertEquals("1dp", ((Element) strokes.item(1)).getAttribute("android:width"));
        org.w3c.dom.NodeList corners = outline.getElementsByTagName("corners");
        assertEquals(((Element) corners.item(0)).getAttribute("android:radius"),
                ((Element) corners.item(1)).getAttribute("android:radius"));
        assertEquals("7dp", ((Element) corners.item(0)).getAttribute("android:radius"));
        Element thumbnail = read("drawable/edify_recent_thumbnail_clip.xml");
        assertEquals("7dp", ((Element) thumbnail.getElementsByTagName("corners").item(0))
                .getAttribute("android:radius"));
    }

    @Test public void sharedRowSurfaceAndStrokeUseTheSameInsetAndRoundedBounds() throws Exception {
        Element row = read("layout/edify_local_song_row.xml");
        assertEquals("@drawable/edify_liked_song_outline", row.getAttribute("android:background"));
        assertEquals("56dp", row.getAttribute("android:layout_height"));
        Element drawable = read("drawable/edify_liked_song_outline.xml");
        assertEquals("layer-list", drawable.getTagName());
        Element layer = (Element) drawable.getElementsByTagName("item").item(3);
        for (String side : new String[] {"top", "bottom", "left", "right"}) {
            assertEquals("3dp", layer.getAttribute("android:" + side));
        }
        assertEquals(2, layer.getElementsByTagName("solid").getLength());
        assertEquals(2, layer.getElementsByTagName("stroke").getLength());
        Element focusedStroke = (Element) layer.getElementsByTagName("stroke").item(0);
        Element restingStroke = (Element) layer.getElementsByTagName("stroke").item(1);
        assertEquals("2dp", focusedStroke.getAttribute("android:width"));
        assertEquals("@color/edify_glass_focus", focusedStroke.getAttribute("android:color"));
        assertEquals("1dp", restingStroke.getAttribute("android:width"));
        assertEquals("@color/edify_glass_border", restingStroke.getAttribute("android:color"));
        assertEquals("4dp", ((Element) layer.getElementsByTagName("corners").item(0)).getAttribute("android:radius"));
        assertEquals("4dp", ((Element) layer.getElementsByTagName("corners").item(1)).getAttribute("android:radius"));
    }

    private static Element read(String relative) throws Exception {
        Path path = Paths.get("src/main/res").resolve(relative);
        if (!Files.exists(path)) path = Paths.get("smarttubetv").resolve(path);
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile()).getDocumentElement();
    }

    @Test public void downOnlyLeavesTheLocalShelfWhenAccountCardsArePresent() {
        assertTrue(LocalPlaylistsFragment.hasShelfBelow(true, 1));
        assertFalse(LocalPlaylistsFragment.hasShelfBelow(true, 0));
        assertFalse(LocalPlaylistsFragment.hasShelfBelow(false, 23));
    }

    @Test public void accountRightShortcutTracksTheLastDisplayedIdentity() {
        assertTrue(LocalPlaylistsFragment.isFinalAccountCard("remote:b", "remote:b"));
        assertFalse(LocalPlaylistsFragment.isFinalAccountCard("remote:b", "remote:c"));
        assertFalse(LocalPlaylistsFragment.isFinalAccountCard(null, "remote:b"));
    }

    @Test public void galleryArtworkFitsTheViewportWithAClampedSize() {
        assertEquals(185, EdifyPlaylistGalleryCard.artworkSize(924, 18, 144, 200));
        assertEquals(144, EdifyPlaylistGalleryCard.artworkSize(600, 18, 144, 200));
        assertEquals(200, EdifyPlaylistGalleryCard.artworkSize(1200, 18, 144, 200));
    }

    @Test public void rightmostShelfCardIsDirectionAwareAndEmptyShelvesNeverIntercept() {
        assertTrue(LocalPlaylistsFragment.isRightmost(4, 5, false));
        assertFalse(LocalPlaylistsFragment.isRightmost(3, 5, false));
        assertTrue(LocalPlaylistsFragment.isRightmost(0, 5, true));
        assertFalse(LocalPlaylistsFragment.isRightmost(4, 5, true));
        assertFalse(LocalPlaylistsFragment.isRightmost(-1, 0, false));
    }

    @Test public void oldAccountResultsCannotPublishAfterChangingModeOrReloading() {
        assertTrue(LocalPlaylistsFragment.acceptsAccountResult(3, 3, LocalPlaylists.Mode.ACCOUNT));
        assertTrue(LocalPlaylistsFragment.acceptsAccountResult(3, 3, LocalPlaylists.Mode.MERGE));
        assertFalse(LocalPlaylistsFragment.acceptsAccountResult(3, 3, LocalPlaylists.Mode.LOCAL));
        assertFalse(LocalPlaylistsFragment.acceptsAccountResult(3, 4, LocalPlaylists.Mode.MERGE));
        assertFalse(LocalPlaylistsFragment.acceptsAccountResult(3, 4, null));
    }
}
