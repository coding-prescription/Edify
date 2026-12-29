package com.liskovsoft.smartyoutubetv2.common.exoplayer.controller;

import com.google.android.exoplayer2.PlaybackParameters;

import org.junit.Test;

import static org.junit.Assert.*;

public class EdifyPlaybackParametersTest {
    @Test public void userSpeedOverwritesPitchButIndependentPitchAndRestoreDoNot() {
        PlaybackParameters faster = EdifyPlaybackParameters.userSpeed(1.25f, false, false);
        assertEquals(1.25f, faster.speed, 0);
        assertEquals(1.25f, faster.pitch, 0);
        PlaybackParameters custom = EdifyPlaybackParameters.withPitch(faster, .99f);
        assertEquals(1.25f, custom.speed, 0);
        assertEquals(.99f, custom.pitch, 0);
        assertEquals(.99f, EdifyPlaybackParameters.restoreSpeed(custom, 1f, false).pitch, 0);
        PlaybackParameters slower = EdifyPlaybackParameters.userSpeed(.85f, false, false);
        assertEquals(.85f, slower.speed, 0);
        assertEquals(.85f, slower.pitch, 0);
    }

    @Test public void lockRejectsUserChangesAndOnlyExplicitResetSynchronizesPitch() {
        PlaybackParameters custom = new PlaybackParameters(.85f, .99f);
        assertNull(EdifyPlaybackParameters.userSpeed(1.25f, true, false));
        assertNull(EdifyPlaybackParameters.userSpeed(1f, true, false));
        assertEquals(.99f, EdifyPlaybackParameters.restoreSpeed(custom, .85f, true).pitch, 0);
        PlaybackParameters reset = EdifyPlaybackParameters.userSpeed(1f, true, true);
        assertEquals(1f, reset.speed, 0);
        assertEquals(1f, reset.pitch, 0);
    }
}
