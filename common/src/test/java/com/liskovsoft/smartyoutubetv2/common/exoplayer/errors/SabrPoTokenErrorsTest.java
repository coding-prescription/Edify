package com.liskovsoft.smartyoutubetv2.common.exoplayer.errors;

import com.google.android.exoplayer2.ExoPlaybackException;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.PoTokenError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrPoTokenError;
import com.google.android.exoplayer2.source.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus;
import com.google.android.exoplayer2.upstream.Loader.UnexpectedLoaderException;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class SabrPoTokenErrorsTest {
    @Test
    public void recognizesFatalErrorThroughPlaybackAndLoaderWrappers() {
        PoTokenError error = new PoTokenError(PoTokenStatus.PENDING_MISSING);
        Throwable wrapped = ExoPlaybackException.createForSource(new UnexpectedLoaderException(error));

        assertSame(error, SabrPoTokenErrors.find(wrapped));
        assertEquals("PENDING_MISSING", SabrPoTokenErrors.statusName(SabrPoTokenErrors.find(wrapped)));
    }

    @Test
    public void recognizesDirectAndWrappedManifestErrorsWithoutReadingTheMessage() {
        SabrPoTokenError error = new SabrPoTokenError("arbitrary message", PoTokenStatus.INVALID);

        assertSame(error, SabrPoTokenErrors.find(error));
        assertSame(error, SabrPoTokenErrors.find(new IOException(new IllegalStateException(error))));
        assertEquals("INVALID", SabrPoTokenErrors.statusName(error));
        assertEquals("UNKNOWN", SabrPoTokenErrors.statusName(new SabrPoTokenError("arbitrary message")));
    }

    @Test
    public void unrelatedMessagesAndCyclicCausesDoNotClassifyAsTokenErrors() {
        IOException first = new IOException("PoTokenError");
        IOException second = new IOException(first);
        first.initCause(second);

        assertNull(SabrPoTokenErrors.find(first));
        assertNull(SabrPoTokenErrors.find(null));
    }
}
