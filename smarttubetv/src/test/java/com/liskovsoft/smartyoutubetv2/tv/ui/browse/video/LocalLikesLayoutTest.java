package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

public class LocalLikesLayoutTest {
    @Test public void rowBoundsIncludeTheTransparentEndOfTheGlowAtFractionalDensities() {
        for (float density : new float[]{0.75f, 1f, 1.25f, 1.5f, 2f}) {
            float spread = com.liskovsoft.smartyoutubetv2.tv.ui.common.EdifyFocusGlow.SPREAD_DP * density;
            assertTrue(EdifyLikesTrackRow.glowInset(density) >= spread + 1);
            assertTrue(EdifyLikesTrackRow.glowInset(density) < spread + 2);
        }
    }

    @Test public void runtimeUsesAnApproximationWithoutTechnicalLabels() throws Exception {
        String strings = resource("values", "edify_likes_collection").getDocumentElement().getTextContent();
        assertFalse(strings.contains(" known"));
        assertTrue(strings.contains("~%1$s"));
        assertTrue(strings.contains("of music"));
    }

    @Test
    public void songMetadataTruncatesInsideAFixedRowAndTrailingColumn() throws Exception {
        Document layout = layout("edify_local_song_row");
        Element row = layout.getDocumentElement();
        assertEquals("match_parent", attr(row, "layout_width"));
        assertEquals("56dp", attr(row, "layout_height"));
        assertEquals("72dp", attr(view(layout, "edify_local_thumbnail"), "layout_width"));
        assertEquals("40dp", attr(view(layout, "edify_local_thumbnail"), "layout_height"));
        for (String id : new String[]{"edify_local_title", "edify_local_artist"}) {
            Element text = view(layout, id);
            assertEquals("1", attr(text, "maxLines"));
            assertEquals("end", attr(text, "ellipsize"));
            Element metadata = (Element) text.getParentNode();
            assertEquals("0dp", attr(metadata, "layout_width"));
            assertEquals("1", attr(metadata, "layout_weight"));
        }
        Element heart = view(layout, "edify_local_heart");
        assertEquals("ImageButton", heart.getTagName());
        assertEquals("true", attr(heart, "focusable"));
        assertEquals("@drawable/edify_library_heart_focus", attr(heart, "background"));
        assertEquals("@drawable/edify_library_heart_state", attr(heart, "src"));
        assertEquals("@string/edify_local_likes_remove", attr(heart, "contentDescription"));
        Element duration = view(layout, "edify_local_duration");
        assertEquals("58dp", attr(duration, "layout_width"));
        assertEquals("end", attr(duration, "gravity"));
    }

    @Test
    public void stationaryCollectionPanelSitsBesideIndependentGrid() throws Exception {
        Document library = layout("edify_local_library");
        Element panel = view(library, "edify_likes_collection");
        Element sort = view(library, "edify_local_sort");
        Element grid = view(library, "browse_grid_dock");
        Element cover = view(library, "edify_likes_cover");
        Element emptySearch = view(library, "edify_local_empty_search");
        Element content = view(library, "edify_local_header_content");
        assertSame(panel, sort.getParentNode());
        assertSame(panel, cover.getParentNode());
        assertEquals("false", attr(cover, "focusable"));
        assertEquals("horizontal", attr(content, "orientation"));
        assertEquals("29", attr(panel, "layout_weight"));
        Element tracks = (Element) grid.getParentNode();
        assertSame(content, tracks.getParentNode());
        assertEquals("71", attr(tracks, "layout_weight"));
        assertEquals("match_parent", attr(grid, "layout_height"));
        assertEquals("@id/edify_local_sort", attr(emptySearch, "nextFocusUp"));
    }

    @Test
    public void likesTrackRowReservesGlowAndFixedColumns() throws Exception {
        Document layout = layout("edify_likes_track_row");
        Element row = layout.getDocumentElement();
        assertEquals("70dp", attr(row, "layout_height"));
        assertEquals("7dp", attr(row, "paddingTop"));
        assertEquals("7dp", attr(row, "paddingBottom"));
        for (int i = 0; i < layout.getElementsByTagName("TextView").getLength(); i++) {
            assertFalse(attr((Element) layout.getElementsByTagName("TextView").item(i), "id")
                    .endsWith("edify_likes_track_number"));
        }
        assertEquals("64dp", attr(view(layout, "edify_local_thumbnail"), "layout_width"));
        assertEquals("36dp", attr(view(layout, "edify_local_thumbnail"), "layout_height"));
        assertEquals("48dp", attr(view(layout, "edify_local_duration"), "layout_width"));
        assertEquals("invisible", attr(view(layout, "edify_likes_playing"), "visibility"));
        assertEquals("21dp", attr((Element) view(layout, "edify_likes_playing").getParentNode(), "layout_width"));
        assertEquals("true", attr(view(layout, "edify_local_heart"), "focusable"));
    }

    @Test
    public void heartOnlyShowsTheSlashWhenFocused() throws Exception {
        Document state = resource("drawable", "edify_library_heart_state");
        NodeList items = state.getElementsByTagName("item");
        assertEquals("true", attr((Element) items.item(0), "state_focused"));
        assertEquals("@drawable/edify_library_heart_remove", attr((Element) items.item(0), "drawable"));
        assertEquals("@drawable/edify_favorite_filled", attr((Element) items.item(1), "drawable"));
        assertEquals("vector", resource("drawable", "edify_library_heart_remove").getDocumentElement().getTagName());
    }

    @Test
    public void heartVectorsUseLiteralPaletteColorsForPre21Rasterization() throws Exception {
        NodeList filled = resource("drawable", "edify_favorite_filled").getElementsByTagName("path");
        assertEquals("#AA5FF9", attr((Element) filled.item(0), "fillColor"));
        assertEquals("#AA5FF9", attr((Element) filled.item(0), "strokeColor"));

        NodeList slashed = resource("drawable", "edify_library_heart_remove").getElementsByTagName("path");
        assertEquals("#AA5FF9", attr((Element) slashed.item(0), "fillColor"));
        assertEquals("#5A15E5", attr((Element) slashed.item(1), "strokeColor"));
        assertEquals("#FFFFFF", attr((Element) slashed.item(2), "strokeColor"));
    }

    private static Document layout(String name) throws Exception {
        return resource("layout", name);
    }

    private static Document resource(String type, String name) throws Exception {
        Path path = Paths.get("src/main/res", type, name + ".xml");
        if (!Files.exists(path)) path = Paths.get("smarttubetv").resolve(path);
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile());
    }

    private static Element view(Document document, String id) {
        NodeList nodes = document.getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (("@+id/" + id).equals(attr(element, "id"))) return element;
        }
        throw new AssertionError("Missing view " + id);
    }

    private static String attr(Element view, String name) {
        return view.getAttribute("android:" + name);
    }
}
