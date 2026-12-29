package com.liskovsoft.smartyoutubetv2.tv.ui.main;

/** Synchronous process barrier. Do not start client factories while installing a provider. */
final class StartupTls {
    enum Result { PLATFORM, INSTALLED, PRESENT, UNAVAILABLE }

    interface Policy {
        boolean selected();
        boolean available();
        int install();
    }

    private Result result;

    synchronized Result initialize(Policy policy, boolean probeFirst) {
        if (result != null) return result;
        try {
            // Preserve early JNI resolution on legacy TV firmware.
            if (probeFirst && !policy.available()) return result = Result.UNAVAILABLE;
            if (!policy.selected()) return result = Result.PLATFORM;
            if (!probeFirst && !policy.available()) return result = Result.UNAVAILABLE;
            int position = policy.install();
            result = position == 1 ? Result.INSTALLED : position == -1 ? Result.PRESENT : Result.UNAVAILABLE;
        } catch (LinkageError | RuntimeException unavailable) {
            // As before, retain the OS trust configuration. Never replace a verifier.
            result = Result.UNAVAILABLE;
        }
        return result;
    }
}
