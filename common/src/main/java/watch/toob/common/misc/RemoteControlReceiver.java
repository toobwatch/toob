package watch.toob.common.misc;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.app.presenters.AddDevicePresenter;
import watch.toob.common.utils.Utils;

public class RemoteControlReceiver extends BroadcastReceiver {
    private static final String TAG = RemoteControlReceiver.class.getSimpleName();

    @SuppressLint("UnsafeProtectedBroadcastReceiver")
    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "Initializing remote control listener...");

        try {
            AddDevicePresenter.endStaleTrial(context);
            Utils.updateRemoteControlService(context);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
