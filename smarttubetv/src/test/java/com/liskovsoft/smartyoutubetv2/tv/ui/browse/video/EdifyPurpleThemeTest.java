package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertEquals;

public class EdifyPurpleThemeTest {
    @Test
    public void existingEdifyStylesResolvePurpleRolesAndReadableSelectedText() throws Exception {
        Document styles = read("values", "styles");
        Element browse = named(styles.getElementsByTagName("style"), "App.Theme.Edify.Browse");
        Element player = named(styles.getElementsByTagName("style"), "App.Theme.Edify.Player");
        Element settings = named(styles.getElementsByTagName("style"), "App.Theme.Edify.Preferences");
        assertEquals("@color/edify_selection_purple", item(browse, "cardSelectedBackground"));
        assertEquals("@color/card_default_text", item(browse, "edifySelectedTextColor"));
        assertEquals("@drawable/edify_sidebar_purple_focus", item(browse, "edifyHeaderFocusBackground"));
        assertEquals("@color/edify_playback_purple", item(player, "playbackProgressPrimaryColor"));
        assertEquals("@color/edify_secondary_blue", item(player, "playbackProgressSecondaryColor"));
        assertEquals("@color/edify_library_focus", item(settings, "android:colorAccent"));
        assertEquals("#5A15E5", color("colors", "edify_selection_purple"));
        assertEquals("#1F2CF2", color("colors", "edify_secondary_blue"));
        assertEquals("#922AF8", color("colors", "edify_playback_purple"));
        assertEquals("#B26EF9", color("edify_library_polish", "edify_library_focus"));
        assertEquals("#AA5FF9", color("edify_library_polish", "edify_library_heart"));
    }

    @Test public void browseAndSearchGradientUsesTheAmbientPalette() throws Exception {
        Document resource = read("values", "edify_browse_gradient");
        NodeList colors = named(resource.getElementsByTagName("integer-array"), "edify_browse_gradient_colors")
                .getElementsByTagName("item");
        String[] expected = {"0xFF090E17", "0xFF111827", "0x82364C78", "0x644A3869", "0x59906B48"};
        assertEquals(expected.length, colors.getLength());
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], colors.item(i).getTextContent());
    }

    private static String item(Element style, String name) {
        return named(style.getElementsByTagName("item"), name).getTextContent().trim();
    }

    private static String color(String file, String name) throws Exception {
        return named(read("values", file).getElementsByTagName("color"), name).getTextContent().trim();
    }

    private static Element named(NodeList nodes, String name) {
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (name.equals(element.getAttribute("name"))) return element;
        }
        throw new AssertionError("Missing resource " + name);
    }

    private static Document read(String type, String name) throws Exception {
        Path path = Paths.get("src/main/res", type, name + ".xml");
        if (!Files.exists(path)) path = Paths.get("smarttubetv").resolve(path);
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile());
    }
}
