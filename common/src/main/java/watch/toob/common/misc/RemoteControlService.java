package watch.toob.common.misc;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

import androidx.annotation.Nullable;

import watch.toob.sharedutils.helpers.AppInfoHelpers;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.locale.LocaleContextWrapper;
import watch.toob.sharedutils.locale.LocaleUpdater;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.R;
import watch.toob.common.app.presenters.AddDevicePresenter;
import watch.toob.common.app.presenters.PlaybackPresenter;
import watch.toob.common.app.views.ViewManager;
import watch.toob.common.prefs.RemoteControlData;
import watch.toob.common.utils.Utils;
import watch.toob.youtubeapi.service.YouTubeServiceManager;

public class RemoteControlService extends Service {
    private static final String TAG = RemoteControlService.class.getSimpleName();
    private static final int NOTIFICATION_ID = RemoteControlService.class.hashCode();

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleContextWrapper.wrap(base, LocaleUpdater.getSavedLocale(base)));
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        Log.d(TAG, "onBind: %s", Helpers.toString(intent));

        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        try {
            startForeground(NOTIFICATION_ID, createNotification());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand: %s", Helpers.toString(intent));

        if (intent == null) {
            AddDevicePresenter.endStaleTrial(getApplicationContext());
        }

        PlaybackPresenter.instance(getApplicationContext());
        StreamReminderService.instance(getApplicationContext()).startStop();
        updateDialServer();

        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        DialServer.startStop(false, null);
        super.onDestroy();
    }

    private void updateDialServer() {
        Context context = getApplicationContext();
        RemoteControlData data = RemoteControlData.instance(context);
        DialServer.startStop(data.isDialEnabled(), () -> new DialServer(
                context,
                data.getDialUdn(),
                String.format("%s (%s)", Helpers.getUserDeviceName(context), AppInfoHelpers.getAppLabel(context)),
                YouTubeServiceManager.instance().getRemoteControlService(),
                () -> ViewManager.instance(context).moveAppToForeground()));
    }

    private Notification createNotification() {
        String remoteControl = getString(R.string.settings_remote_control);
        String serviceStarted = getString(R.string.background_service_started);

        return Utils.createNotification(
                getApplicationContext(),
                getApplicationInfo().icon,
                String.format("%s: %s", remoteControl, serviceStarted),
                ViewManager.instance(getApplicationContext()).getRootActivity());
    }
}
