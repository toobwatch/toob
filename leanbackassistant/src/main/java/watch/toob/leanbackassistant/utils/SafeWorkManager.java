package watch.toob.leanbackassistant.utils;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.os.UserManagerCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import watch.toob.sharedutils.mylogger.Log;

public final class SafeWorkManager {
    private static final String TAG = SafeWorkManager.class.getSimpleName();
    @Nullable
    private final WorkManager mDelegate;

    private SafeWorkManager(@Nullable WorkManager delegate) {
        mDelegate = delegate;
    }

    @NonNull
    public static SafeWorkManager getInstance(@Nullable Context context) {
        if (context == null) {
            return new SafeWorkManager(null);
        }

        try {
            return new SafeWorkManager(WorkManager.getInstance(context.getApplicationContext()));
        } catch (IllegalStateException e) {
            if (!isDirectBootError(e)) {
                throw e;
            }

            Log.e(TAG, "WorkManager is unavailable on this device: %s (deviceProtectedStorage=%s, userUnlocked=%s)",
                    e.getMessage(), ContextCompat.isDeviceProtectedStorage(context.getApplicationContext()),
                    UserManagerCompat.isUserUnlocked(context.getApplicationContext()));
            return new SafeWorkManager(null);
        }
    }

    private static boolean isDirectBootError(IllegalStateException e) {
        String message = e.getMessage();

        return message != null && message.contains("direct boot");
    }

    public void enqueueUniquePeriodicWork(@NonNull String uniqueWorkName, @NonNull ExistingPeriodicWorkPolicy policy, @NonNull PeriodicWorkRequest request) {
        if (mDelegate != null) {
            mDelegate.enqueueUniquePeriodicWork(uniqueWorkName, policy, request);
        }
    }

    public void cancelUniqueWork(@NonNull String uniqueWorkName) {
        if (mDelegate != null) {
            mDelegate.cancelUniqueWork(uniqueWorkName);
        }
    }
}
