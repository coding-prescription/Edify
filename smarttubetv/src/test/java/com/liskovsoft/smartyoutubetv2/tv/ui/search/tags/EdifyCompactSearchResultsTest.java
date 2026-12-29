package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import org.junit.Test;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import org.w3c.dom.Element;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

public class EdifyCompactSearchResultsTest {
    @Test
    public void resultUsesFixedHeightAndSingleLineMetadata() throws Exception {
        Path path = Paths.get("src/main/res/layout/edify_search_result_row.xml");
        if (!Files.exists(path)) path = Paths.get("smarttubetv").resolve(path);
        Element row = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile())
                .getDocumentElement();
        assertEquals("60dp", row.getAttribute("android:layout_height"));
        assertEquals("match_parent", row.getAttribute("android:layout_width"));
        assertEquals("@drawable/edify_local_song_focus", row.getAttribute("android:background"));
        assertEquals(0, row.getElementsByTagName("ImageButton").getLength());
        for (int i = 0; i < 2; i++) {
            Element text = (Element) row.getElementsByTagName("TextView").item(i);
            assertEquals("1", text.getAttribute("android:maxLines"));
            assertEquals("end", text.getAttribute("android:ellipsize"));
        }
    }

    @Test
    public void onlyTypedChannelsGetALabel() {
        Video result = new Video();
        result.channelId = "UC-example";
        result.title = "Channel";
        result.itemType = MediaItem.TYPE_VIDEO;
        assertFalse(EdifyCompactSearchResults.hasChannelLabel(result));
        result.itemType = MediaItem.TYPE_PLAYLIST;
        assertFalse(EdifyCompactSearchResults.hasChannelLabel(result));
        result.itemType = MediaItem.TYPE_CHANNEL;
        assertTrue(EdifyCompactSearchResults.hasChannelLabel(result));
    }

    @Test
    public void searchReservesTwentyDpAroundTheInputAndBelowTheBar() throws Exception {
        Path path = Paths.get("src/main/res/values/edify_compact_search.xml");
        if (!Files.exists(path)) path = Paths.get("smarttubetv").resolve(path);
        Element values = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile())
                .getDocumentElement();
        java.util.Map<String, String> dimensions = new java.util.HashMap<>();
        org.w3c.dom.NodeList nodes = values.getElementsByTagName("dimen");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element dimen = (Element) nodes.item(i);
            dimensions.put(dimen.getAttribute("name"), dimen.getTextContent());
        }
        assertEquals("20dp", dimensions.get("edify_search_input_side_margin"));
        assertEquals("20dp", dimensions.get("edify_search_results_clearance"));
        assertEquals("20dp", dimensions.get("edify_integrated_search_gap"));
        assertEquals("48dp", dimensions.get("edify_integrated_search_field_height"));
        assertEquals("12dp", dimensions.get("edify_integrated_search_results_gap"));
    }

    @Test
    public void durationNeverSubstitutesPopularityOrOtherBadges() {
        assertEquals("1:30", EdifyCompactSearchResults.duration(90000, null));
        assertEquals("2:00:00", EdifyCompactSearchResults.duration(7200000, null));
        assertEquals("4:15", EdifyCompactSearchResults.duration(-1, "4:15"));
        assertNull(EdifyCompactSearchResults.duration(-1, "42K views"));
        assertNull(EdifyCompactSearchResults.duration(-1, "LIVE"));
    }
}
