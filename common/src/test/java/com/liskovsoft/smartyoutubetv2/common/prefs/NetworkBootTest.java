package com.liskovsoft.smartyoutubetv2.common.prefs;

import org.junit.Test;
import static org.junit.Assert.*;

public class NetworkBootTest {
    @Test public void respectsExistingDefaultsAndSerializedFirstSlot() {
        assertTrue(NetworkData.conscryptFlag(null, 19));
        assertFalse(NetworkData.conscryptFlag(null, 34));
        assertFalse(NetworkData.conscryptFlag(" ", 34));
        assertTrue(NetworkData.conscryptFlag("true%OB%false", 34));
        assertFalse(NetworkData.conscryptFlag("false%OB%true", 19));
    }
}
