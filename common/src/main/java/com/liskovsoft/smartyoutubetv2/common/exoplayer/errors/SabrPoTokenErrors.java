package com.liskovsoft.smartyoutubetv2.common.exoplayer.errors;

import com.google.android.exoplayer2.source.sabr.parser.exceptions.PoTokenError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrPoTokenError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrStreamError;
import com.google.android.exoplayer2.source.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public final class SabrPoTokenErrors {
    private SabrPoTokenErrors() {}

    public static SabrStreamError find(Throwable error) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable cause = error; cause != null && seen.add(cause); cause = cause.getCause()) {
            if (cause instanceof PoTokenError || cause instanceof SabrPoTokenError) {
                return (SabrStreamError) cause;
            }
        }
        return null;
    }

    public static String statusName(SabrStreamError error) {
        PoTokenStatus status = null;
        if (error instanceof PoTokenError) {
            status = ((PoTokenError) error).status;
        } else if (error instanceof SabrPoTokenError) {
            status = ((SabrPoTokenError) error).status;
        }
        return status == null ? "UNKNOWN" : status.name();
    }
}
