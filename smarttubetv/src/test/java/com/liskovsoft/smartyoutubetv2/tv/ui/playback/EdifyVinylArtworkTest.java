package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.liskovsoft.smartyoutubetv2.tv.ui.browse.EdifyArtworkColor;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE)
public class EdifyVinylArtworkTest {
    @Test public void artworkUsesDistinctRepresentativeHues() {
        int[] pixels = new int[1024];
        java.util.Arrays.fill(pixels, 0, 700, Color.RED);
        java.util.Arrays.fill(pixels, 700, 1024, Color.BLUE);
        int[] palette = EdifyArtworkColor.samplePair(pixels);
        assertTrue(Color.red(palette[0]) > Color.blue(palette[0]));
        assertTrue(Color.blue(palette[1]) > Color.red(palette[1]));
    }

    @Test public void vinylTextureAndCacheHaveFixedLimits() {
        EdifyVinylArtwork artwork = new EdifyVinylArtwork(null);
        assertEquals(480, artwork.record.getWidth());
        assertEquals(480, artwork.record.getHeight());
        assertEquals(Bitmap.Config.ARGB_8888, artwork.record.getConfig());
        assertEquals(192, EdifyVinylArtwork.LABEL_SIZE);
        assertEquals(4, EdifyVinylArtwork.CACHE.maxSize());
    }
}
