package com.liskovsoft.smartyoutubetv2.common.prefs;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EdifyThemeDefaultTest {
    @Test
    public void onlyBetaDefaultsToTheExistingEdifySchemeIndex() {
        assertEquals(0, MainUIData.defaultColorSchemeIndex("org.smarttube.beta"));
        assertEquals(1, MainUIData.defaultColorSchemeIndex("org.smarttube.stable"));
        assertEquals(1, MainUIData.defaultColorSchemeIndex("org.smarttube.fdroid"));
    }
}
