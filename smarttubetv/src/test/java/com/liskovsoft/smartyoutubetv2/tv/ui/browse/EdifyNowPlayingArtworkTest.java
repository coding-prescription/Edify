package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.graphics.Color;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class EdifyNowPlayingArtworkTest {
    @Test public void headerRejectsIsolatedColorAndPreservesMonochrome() {
        int[] pixels = new int[100];
        Arrays.fill(pixels, 0xffcccccc);
        pixels[0] = 0xffff0000;
        int[] palette = EdifyArtworkColor.headerPalette(pixels);
        assertEquals(Color.red(palette[0]), Color.green(palette[0]));
        assertEquals(Color.red(palette[1]), Color.blue(palette[1]));
        assertTrue(Color.alpha(palette[0]) < 255);
        assertTrue(Color.alpha(palette[1]) < 255);
        assertArrayEquals(new int[]{0xe8252d3b, 0xd9252d3b}, EdifyArtworkColor.headerPalette(new int[64]));
    }

    @Test public void relatedShadesBeatIncidentalPixelsAndSecondarySwatchFormsGradient() {
        int[] pixels = new int[100];
        Arrays.fill(pixels, 0xffcccccc);
        Arrays.fill(pixels, 0, 18, 0xffaa1622);
        Arrays.fill(pixels, 18, 38, 0xffe43020);
        Arrays.fill(pixels, 38, 57, 0xff1334ef);
        pixels[99] = 0xff00ff00;
        int[] palette = EdifyArtworkColor.headerPalette(pixels);
        assertTrue(Color.red(palette[0]) > Color.blue(palette[0]) + 39);
        assertTrue(Color.blue(palette[1]) > Color.red(palette[1]) + 39);
        assertTrue(Color.red(palette[0]) <= 123);
    }

    @Test public void prominentArtworkColorsKeepTheirHue() {
        int[] pixels = new int[80];
        float[] hsv = new float[3];
        for (int hue : new int[]{0, 30, 120, 225, 285}) {
            Arrays.fill(pixels, Color.HSVToColor(new float[]{hue, .8f, .9f}));
            int[] palette = EdifyArtworkColor.headerPalette(pixels);
            Color.colorToHSV(palette[0], hsv);
            assertEquals(hue, hsv[0], 2f);
            assertTrue(hsv[1] >= .43f && hsv[1] <= .47f);
        }
    }

    @Test public void squareArtworkCornersFitInsideTheCapsuleBorder() {
        int capsuleRadius = 26;
        int artRadius = EdifyNowPlayingButton.ARTWORK_RADIUS_DP;
        int artworkCenterY = (52 - EdifyNowPlayingButton.ARTWORK_SIZE_DP) / 2 + artRadius;
        int artworkCenterX = EdifyNowPlayingButton.ARTWORK_INSET_DP + artRadius;
        double outermostPoint = Math.hypot(capsuleRadius - artworkCenterX, capsuleRadius - artworkCenterY) + artRadius;
        assertTrue(outermostPoint < capsuleRadius - 1);
    }

    @Test public void oldAndClearedArtworkRequestsCannotPublishColor() {
        Object old = new Object();
        Object current = new Object();
        assertTrue(EdifyNowPlayingButton.isCurrent(current, current));
        assertFalse(EdifyNowPlayingButton.isCurrent(current, old));
        assertFalse(EdifyNowPlayingButton.isCurrent(null, current));
    }
}
