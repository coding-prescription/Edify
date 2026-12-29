package com.liskovsoft.smartyoutubetv2.common.exoplayer.controller;

import com.google.android.exoplayer2.PlaybackParameters;

final class EdifyPlaybackParameters {
    static PlaybackParameters userSpeed(float speed, boolean locked, boolean lockReset) {
        if (!(speed > 0) || Float.isInfinite(speed) || (locked && !lockReset)) return null;
        float accepted = lockReset ? 1f : speed;
        return new PlaybackParameters(accepted, accepted);
    }

    static PlaybackParameters restoreSpeed(PlaybackParameters current, float speed, boolean locked) {
        return new PlaybackParameters(locked ? 1f : speed, current.pitch);
    }

    static PlaybackParameters withPitch(PlaybackParameters current, float pitch) {
        return new PlaybackParameters(current.speed, pitch);
    }
}
