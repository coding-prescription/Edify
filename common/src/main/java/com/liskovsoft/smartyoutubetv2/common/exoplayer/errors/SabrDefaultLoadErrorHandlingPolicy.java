package com.liskovsoft.smartyoutubetv2.common.exoplayer.errors;

import com.google.android.exoplayer2.util.EdifyAudioLog;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrStreamError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrBackoffError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrReloadPlayerError;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;

import java.io.IOException;

public class SabrDefaultLoadErrorHandlingPolicy extends DashDefaultLoadErrorHandlingPolicy {
    private final EdifyAudioLog.ErrorLimiter sabrErrorLog = new EdifyAudioLog.ErrorLimiter();
    private final EdifyAudioLog.ErrorLimiter poTokenErrorLog = new EdifyAudioLog.ErrorLimiter();
    private static final String TAG = SabrDefaultLoadErrorHandlingPolicy.class.getSimpleName();

    @Override
    public long getBlacklistDurationMsFor(int dataType, long loadDurationMs, IOException exception, int errorCount) {
        return super.getBlacklistDurationMsFor(dataType, loadDurationMs, exception, errorCount);
    }
    
    @Override
    public long getRetryDelayMsFor(int dataType, long loadDurationMs, IOException exception, int errorCount) {
        Throwable cause = exception.getCause();
        SabrStreamError tokenError = SabrPoTokenErrors.find(exception);
        if ((tokenError != null ? poTokenErrorLog : sabrErrorLog).shouldLog()) {
            android.util.Log.w(EdifyAudioLog.TAG, "sabrLoadError poToken=" + (tokenError != null)
                    + " error=" + exception.getClass().getSimpleName()
                    + " cause=" + (cause == null ? "none" : cause.getClass().getSimpleName())
                    + " dataType=" + dataType + " loadMs=" + loadDurationMs
                    + " attempt=" + errorCount
                    + (tokenError == null ? "" : " status=" + SabrPoTokenErrors.statusName(tokenError)));
        }
        if (tokenError != null) {
            return C.TIME_UNSET; // Propagate so recovery can obtain fresh format information.
        }
        if (Helpers.contains(exception.getMessage(), "Wait 5 sec")) {
            return 5_000;
        }

        // The server asked for a fresh player response. Retrying the same request is pointless -
        // it just hammers the server. Make the error fatal so the app reloads the video.
        if (cause instanceof SabrReloadPlayerError) {
            Log.e(TAG, "%s, errorCount: %s", cause.getMessage(), errorCount);
            return C.TIME_UNSET; // fatal, no retry. Propagate to ErrorFixerController
        }

        // The server sent NextRequestPolicy.backoff_time_ms instead of media. Wait it out
        // rather than re-requesting at full speed.
        if (cause instanceof SabrBackoffError) {
            Log.e(TAG, "%s, errorCount: %s", cause.getMessage(), errorCount);
            //long delayMs = ((SabrBackoffError) cause).backoffMs;
            //return delayMs; // not used at a moment but could be changed in future
            return C.TIME_UNSET; // fatal, no retry. Propagate to ErrorFixerController
        }

        return super.getRetryDelayMsFor(dataType, loadDurationMs, exception, errorCount);
    }
}
