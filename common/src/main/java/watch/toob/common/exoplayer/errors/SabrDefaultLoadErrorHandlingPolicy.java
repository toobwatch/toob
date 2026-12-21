package watch.toob.common.exoplayer.errors;

import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.PoTokenError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrBackoffError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrReloadPlayerError;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.mylogger.Log;

import java.io.IOException;

public class SabrDefaultLoadErrorHandlingPolicy extends DashDefaultLoadErrorHandlingPolicy {
    private static final String TAG = SabrDefaultLoadErrorHandlingPolicy.class.getSimpleName();

    @Override
    public long getBlacklistDurationMsFor(int dataType, long loadDurationMs, IOException exception, int errorCount) {
        return super.getBlacklistDurationMsFor(dataType, loadDurationMs, exception, errorCount);
    }
    
    @Override
    public long getRetryDelayMsFor(int dataType, long loadDurationMs, IOException exception, int errorCount) {
        if (Helpers.contains(exception.getMessage(), "Wait 5 sec")) {
            return 5_000;
        }

        Throwable cause = exception.getCause();

        if (cause instanceof SabrReloadPlayerError) {
            Log.e(TAG, "%s, errorCount: %s", cause.getMessage(), errorCount);
            return C.TIME_UNSET;
        }

        if (cause instanceof SabrBackoffError) {
            Log.e(TAG, "%s, errorCount: %s", cause.getMessage(), errorCount);
            return C.TIME_UNSET;
        }

        if (cause instanceof PoTokenError) {
            Log.e(TAG, "%s, errorCount: %s", cause.getMessage(), errorCount);
            return C.TIME_UNSET;
        }

        return super.getRetryDelayMsFor(dataType, loadDurationMs, exception, errorCount);
    }
}
