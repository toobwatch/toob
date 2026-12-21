package watch.toob.common.misc;

import android.content.Context;
import android.os.Build.VERSION;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import watch.toob.leanbackassistant.utils.SafeWorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.app.presenters.settings.BackupSettingsPresenter;
import watch.toob.common.prefs.GeneralData;

import java.util.concurrent.TimeUnit;

public class LocalDriveBackupWorker extends Worker {
    private static final String TAG = LocalDriveBackupWorker.class.getSimpleName();
    private static final String WORK_NAME = TAG;

    public LocalDriveBackupWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    public static void schedule(Context context) {
        if (GeneralData.instance(context).getLocalDriveBackupFreqDays() > 0) {
            scheduleReal(context);
        } else {
            cancel(context);
        }
    }

    private static void scheduleReal(Context context) {
        if (VERSION.SDK_INT < 23) {
            return;
        }

        SafeWorkManager workManager = SafeWorkManager.getInstance(context);

        workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(
                        LocalDriveBackupWorker.class,
                        GeneralData.instance(context).getLocalDriveBackupFreqDays(),
                        TimeUnit.DAYS).addTag(WORK_NAME)
                        .build()
        );
    }

    public static void forceSchedule(Context context) {
        new BackupAndRestoreManager(context).checkPermAndBackup();
        scheduleReal(context);
    }

    public static void cancel(Context context) {
        if (VERSION.SDK_INT < 23) {
            return;
        }

        Log.d(TAG, "Unregistering worker job...");

        SafeWorkManager workManager = SafeWorkManager.getInstance(context);
        workManager.cancelUniqueWork(WORK_NAME);
    }

    @NonNull
    @Override
    public Result doWork() {
        if (BackupSettingsPresenter.hasInstance()) {
            return Result.retry();
        }

        Log.d(TAG, "Starting worker %s...", this);

        new BackupAndRestoreManager(getApplicationContext()).backupData();

        return Result.success();
    }
}
