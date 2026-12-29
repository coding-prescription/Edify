package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

public class EdifyHorizontalNavigationTest {
    @Test
    public void primaryDestinationsUseExistingSectionIdsAndOverflowKeepsPinnedIds() {
        assertEquals(EdifyHorizontalNavigation.SEARCH, EdifyHorizontalNavigation.sectionAt(0));
        assertEquals(MediaGroup.TYPE_HOME, EdifyHorizontalNavigation.sectionAt(1));
        assertEquals(BrowseSection.ID_LOCAL_LIKES, EdifyHorizontalNavigation.sectionAt(2));
        assertEquals(MediaGroup.TYPE_USER_PLAYLISTS, EdifyHorizontalNavigation.sectionAt(3));
        assertEquals(4, EdifyHorizontalNavigation.tabCount());
        assertTrue(EdifyHorizontalNavigation.isPrimary(MediaGroup.TYPE_HOME));
        assertFalse(EdifyHorizontalNavigation.isPrimary(MediaGroup.TYPE_SETTINGS));
        assertFalse(EdifyHorizontalNavigation.isPrimary(MediaGroup.TYPE_HISTORY));
        assertFalse(EdifyHorizontalNavigation.isPrimary(101));
    }

    @Test
    public void directionalNavigationMirrorsInRtl() {
        assertEquals(-1, EdifyHorizontalNavigation.adjacentTab(0, false, false));
        assertEquals(2, EdifyHorizontalNavigation.adjacentTab(1, true, false));
        assertEquals(0, EdifyHorizontalNavigation.adjacentTab(1, true, true));
        assertEquals(2, EdifyHorizontalNavigation.adjacentTab(1, false, true));
    }

    @Test
    public void tabsKeepSymmetricPaddingAndDistinctFocusAndSelection() throws Exception {
        Element tab = resource("layout", "edify_navigation_tab");
        assertEquals("24dp", tab.getAttribute("android:paddingStart"));
        assertEquals("24dp", tab.getAttribute("android:paddingEnd"));
        assertEquals("@null", tab.getAttribute("android:stateListAnimator"));
        assertEquals("4dp", tab.getAttribute("android:layout_marginStart"));
        assertEquals("4dp", tab.getAttribute("android:layout_marginEnd"));
        Element strip = resource("layout", "edify_horizontal_navigation");
        assertEquals("44dp", strip.getAttribute("android:layout_height"));
        assertEquals("top|center_horizontal", strip.getAttribute("android:layout_gravity"));
        assertEquals("true", strip.getAttribute("android:fillViewport"));
        Element tabs = (Element) strip.getElementsByTagName("LinearLayout").item(0);
        assertEquals("center_horizontal", tabs.getAttribute("android:gravity"));
        Element selector = resource("drawable", "edify_navigation_tab");
        NodeList items = selector.getElementsByTagName("item");
        assertEquals(4, items.getLength());
        assertEquals("true", ((Element) items.item(0)).getAttribute("android:state_focused"));
        assertEquals("true", ((Element) items.item(0)).getAttribute("android:state_selected"));
        assertEquals("true", ((Element) items.item(1)).getAttribute("android:state_focused"));
        assertEquals("true", ((Element) items.item(2)).getAttribute("android:state_selected"));
        assertEquals(0, selector.getElementsByTagName("padding").getLength());
        NodeList corners = selector.getElementsByTagName("corners");
        for (int i = 0; i < corners.getLength(); i++) {
            assertEquals("10dp", ((Element) corners.item(i)).getAttribute("android:radius"));
        }
    }

    @Test
    public void replacementVectorPathsUseLiteralWhiteAndTransparentGeometry() throws Exception {
        for (String icon : new String[]{"edify_tab_likes", "edify_tab_playlists"}) {
            Element vector = resource("drawable", icon);
            assertEquals("19dp", vector.getAttribute("android:width"));
            assertEquals("19dp", vector.getAttribute("android:height"));
            NodeList paths = vector.getElementsByTagName("path");
            assertTrue(paths.getLength() >= 2);
            for (int i = 0; i < paths.getLength(); i++) {
                Element path = (Element) paths.item(i);
                String fill = path.getAttribute("android:fillColor");
                String stroke = path.getAttribute("android:strokeColor");
                assertTrue(fill.equals("#FFFFFF") || fill.equals("#00000000"));
                assertTrue(stroke.isEmpty() || stroke.equals("#FFFFFF"));
                assertFalse(path.getAttribute("android:pathData").isEmpty());
            }
            if (icon.endsWith("playlists")) {
                String backSleeves = ((Element) paths.item(0)).getAttribute("android:pathData");
                assertEquals(6, backSleeves.chars().filter(c -> c == 'M').count());
            }
        }
    }

    @Test public void activeGlassTabHasASeparateFocusedTreatment() throws Exception {
        NodeList items = resource("drawable", "edify_glass_tab").getElementsByTagName("item");
        Element selectedAndFocused = (Element) items.item(0);
        Element selected = (Element) items.item(2);
        assertEquals("true", selectedAndFocused.getAttribute("android:state_focused"));
        assertEquals("true", selectedAndFocused.getAttribute("android:state_selected"));
        assertEquals("true", selected.getAttribute("android:state_selected"));
        assertEquals("", selected.getAttribute("android:state_focused"));
    }

    @Test
    public void utilityDiameterFitsExpandedBoundsEvenWhenHeaderIsNarrow() {
        assertEquals(63, EdifyHeaderBand.expandedDiameter(52, 1.2f));
        assertEquals(52, EdifyHeaderBand.restingDiameter(67, 4, 52, 1.2f));
        int narrow = EdifyHeaderBand.restingDiameter(50, 4, 52, 1.2f);
        assertEquals(38, narrow);
        assertTrue(EdifyHeaderBand.expandedDiameter(narrow, 1.2f) + 4 <= 50);
    }

    @Test
    public void headerSideSpaceRemainsSymmetricAtNarrowWidths() throws Exception {
        assertEquals(180, EdifyHeaderBand.sideSpace(960, 180));
        assertEquals(125, EdifyHeaderBand.sideSpace(500, 180));
        assertEquals(0, EdifyHeaderBand.sideSpace(3, 180));
        assertEquals(com.liskovsoft.smartyoutubetv2.tv.R.drawable.edify_tab_likes, EdifyHorizontalNavigation.iconAt(2));
        NodeList dimensions = resource("values", "edify_horizontal_navigation").getElementsByTagName("dimen");
        assertEquals("edify_navigation_content_gap", ((Element) dimensions.item(1)).getAttribute("name"));
        assertEquals("20dp", dimensions.item(1).getTextContent());
    }

    @Test
    public void playlistsUseTheirOwnZoomClearanceWhileSettingsKeepHomeInset() throws Exception {
        assertFalse(BrowseFragment.usesHomeGridTop(MediaGroup.TYPE_USER_PLAYLISTS));
        assertTrue(BrowseFragment.usesHomeGridTop(MediaGroup.TYPE_SETTINGS));
        assertFalse(BrowseFragment.usesHomeGridTop(MediaGroup.TYPE_HOME));
        assertFalse(BrowseFragment.usesHomeGridTop(BrowseSection.ID_LOCAL_LIKES));
        Element dimen = (Element) resource("values", "edify_horizontal_navigation").getElementsByTagName("dimen").item(1);
        assertEquals("edify_navigation_content_gap", dimen.getAttribute("name"));
        assertEquals("20dp", dimen.getTextContent());
    }

    @Test
    public void onlyPlaylistsAndSettingsChooseNewTopGaps() {
        assertEquals(com.liskovsoft.smartyoutubetv2.tv.R.dimen.edify_playlist_dock_gap,
                BrowseFragment.contentGapResource(MediaGroup.TYPE_USER_PLAYLISTS));
        assertEquals(com.liskovsoft.smartyoutubetv2.tv.R.dimen.edify_settings_dock_gap,
                BrowseFragment.contentGapResource(MediaGroup.TYPE_SETTINGS));
        assertEquals(com.liskovsoft.smartyoutubetv2.tv.R.dimen.edify_navigation_content_gap,
                BrowseFragment.contentGapResource(BrowseSection.ID_LOCAL_LIKES));
        assertEquals(com.liskovsoft.smartyoutubetv2.tv.R.dimen.edify_navigation_content_gap,
                BrowseFragment.contentGapResource(MediaGroup.TYPE_HOME));
    }

    @Test
    public void downEntersOnlyAnActualActiveContentDestination() {
        assertTrue(EdifyHorizontalNavigation.canEnter(MediaGroup.TYPE_HOME));
        assertTrue(EdifyHorizontalNavigation.canEnter(BrowseSection.ID_LOCAL_LIKES));
        assertTrue(EdifyHorizontalNavigation.canEnter(101));
        assertFalse(EdifyHorizontalNavigation.canEnter(EdifyHorizontalNavigation.SEARCH));
    }

    private static Element resource(String type, String name) throws Exception {
        Path path = Paths.get("src/main/res", type, name + ".xml");
        if (!Files.exists(path)) path = Paths.get("smarttubetv").resolve(path);
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile()).getDocumentElement();
    }
}
