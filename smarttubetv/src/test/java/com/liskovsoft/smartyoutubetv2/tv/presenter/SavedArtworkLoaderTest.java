package com.liskovsoft.smartyoutubetv2.tv.presenter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class SavedArtworkLoaderTest {
    @Test public void recycledAndClearedBindingsCannotApplyAnEarlierResult() {
        Object first = new Object();
        Object second = new Object();
        assertTrue(SavedArtworkLoader.isCurrent(first, first));
        assertFalse(SavedArtworkLoader.isCurrent(second, first));
        assertFalse(SavedArtworkLoader.isCurrent(null, first));
        assertFalse(SavedArtworkLoader.isCurrent(null, null));
    }
}
