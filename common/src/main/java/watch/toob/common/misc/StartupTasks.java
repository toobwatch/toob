package watch.toob.common.misc;

import android.content.Context;

import watch.toob.common.app.presenters.AddDevicePresenter;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.utils.Utils;

public class StartupTasks {
    private static final long BACKGROUND_DELAY_MS = 10_000;
    private static boolean sStarted;

    public static void run(Context context) {
        AddDevicePresenter.endStaleTrial(context);
        Utils.updateRemoteControlService(context);

        if (sStarted) {
            return;
        }

        sStarted = true;

        Context appContext = context.getApplicationContext();
        StreamReminderService.instance(context).startStop();
        Utils.postDelayed(() -> runInBackground(appContext), BACKGROUND_DELAY_MS);
    }

    private static void runInBackground(Context context) {
        int historyState = GeneralData.instance(context).getHistoryState();
        if (historyState != GeneralData.HISTORY_AUTO) {
            MediaServiceManager.instance().enableHistory(historyState != GeneralData.HISTORY_DISABLED);
        }
        Utils.updateChannels(context);
        LocalDriveBackupWorker.schedule(context);
    }
}
