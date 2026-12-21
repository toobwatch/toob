package watch.toob.leanbackassistant.channels;

import android.content.Context;
import android.os.Build.VERSION;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import watch.toob.leanbackassistant.utils.SafeWorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.prefs.GlobalPreferences;

import java.util.concurrent.TimeUnit;

@RequiresApi(21)
public class UpdateChannelsWorker extends Worker {
    private static final String TAG = UpdateChannelsWorker.class.getSimpleName();
    private static final String WORK_NAME = "Update channels";
    private static final long REPEAT_INTERVAL_MINUTES = 15;
    private final UpdateChannelsTask mTask;
    private static volatile boolean sIsWorkScheduled;

    public UpdateChannelsWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);

        mTask = new UpdateChannelsTask(context);
    }

    public static void schedule(Context context) {
        if (VERSION.SDK_INT >= 23 && GlobalPreferences.instance(context).isChannelsServiceEnabled()) {
            sIsWorkScheduled = true;

            SafeWorkManager workManager = SafeWorkManager.getInstance(context);

            workManager.enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                    new PeriodicWorkRequest.Builder(UpdateChannelsWorker.class, REPEAT_INTERVAL_MINUTES, TimeUnit.MINUTES).addTag(WORK_NAME).build()
            );
        }
    }

    public static void cancel(Context context) {
        if (VERSION.SDK_INT >= 23 && GlobalPreferences.instance(context).isChannelsServiceEnabled()) {
            Log.d(TAG, "Unregistering Channels update job...");

            SafeWorkManager workManager = SafeWorkManager.getInstance(context);
            workManager.cancelUniqueWork(WORK_NAME);
        }
    }

    @NonNull
    @Override
    public Result doWork() {
        Log.d(TAG, "Starting worker %s...", this);

        if (!Helpers.isAppInForeground() || sIsWorkScheduled) {
            sIsWorkScheduled = false;
            mTask.run();
        }

        return Result.success();
    }
}
