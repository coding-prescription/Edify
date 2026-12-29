package com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EdifySettingsClearanceTest {
    @Test public void viewportReservesHalfOfCenteredFocusExpansion() {
        assertEquals(6, SettingsGridFragment.zoomClearance(112, 1.1f));
        assertEquals(11, SettingsGridFragment.zoomClearance(201, 1.1f));
        assertEquals(0, SettingsGridFragment.zoomClearance(112, 1f));
    }
}
