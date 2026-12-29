package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.SabrPoTokenRecovery.Action;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SabrPoTokenRecoveryTest {
    @Test
    public void fatalAndManifestErrorsShareOneActionForTheSameSource() {
        SabrPoTokenRecovery recovery = new SabrPoTokenRecovery();
        recovery.onSourceChanged("video");

        assertEquals(Action.REFRESH, recovery.onFailure(59_746));
        assertTrue(recovery.isSourceHandled());
        assertEquals(Action.IGNORE_DUPLICATE, recovery.onFailure(59_746));

        recovery.onSourceChanged("video");
        assertFalse(recovery.isSourceHandled());
        assertEquals(Action.SWITCH_CLIENT, recovery.onFailure(59_900));
    }

    @Test
    public void repeatFailuresStopAndAnUnpreparedReplacementKeepsTheResumePosition() {
        SabrPoTokenRecovery recovery = new SabrPoTokenRecovery();
        recovery.onSourceChanged("video");
        assertEquals(Action.REFRESH, recovery.onFailure(59_746));

        recovery.onSourceChanged("video");
        assertEquals(Action.SWITCH_CLIENT, recovery.onFailure(0));
        assertEquals(59_746, recovery.getResumePositionMs());

        recovery.onSourceChanged("video");
        assertEquals(Action.STOP, recovery.onFailure(60_000));
        assertEquals(Action.IGNORE_DUPLICATE, recovery.onFailure(60_000));

        recovery.onSourceChanged("video");
        assertEquals(Action.STOP, recovery.onFailure(60_000));
    }

    @Test
    public void forwardProgressOrADifferentVideoStartsANewRecoveryEpisode() {
        SabrPoTokenRecovery recovery = new SabrPoTokenRecovery();
        recovery.onSourceChanged("video");
        assertEquals(Action.REFRESH, recovery.onFailure(59_746));

        recovery.onSourceChanged("video");
        assertEquals(Action.REFRESH, recovery.onFailure(71_000));

        recovery.onSourceChanged("other");
        assertEquals(Action.REFRESH, recovery.onFailure(1_000));
        assertEquals(1_000, recovery.getResumePositionMs());
    }
}
