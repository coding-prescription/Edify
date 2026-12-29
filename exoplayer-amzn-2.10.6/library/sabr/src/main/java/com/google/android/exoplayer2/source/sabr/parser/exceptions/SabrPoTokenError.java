package com.google.android.exoplayer2.source.sabr.parser.exceptions;

import com.google.android.exoplayer2.source.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus;

public class SabrPoTokenError extends SabrPropagationError {
    public final PoTokenStatus status;

    public SabrPoTokenError(String msg) {
        this(msg, null);
    }

    public SabrPoTokenError(String msg, PoTokenStatus status) {
        super(msg);
        this.status = status;
    }
}
