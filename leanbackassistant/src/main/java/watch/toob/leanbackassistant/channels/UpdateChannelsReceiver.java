package watch.toob.leanbackassistant.channels;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build.VERSION;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.mylogger.Log;

public class UpdateChannelsReceiver extends BroadcastReceiver {
    private static final String TAG = UpdateChannelsReceiver.class.getSimpleName();

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "Synchronizing database");

        if (VERSION.SDK_INT < 21) {
            return;
        }

        if (Helpers.isATVChannelsSupported(context) || Helpers.isATVRecommendationsSupported(context)) {
            UpdateChannelsWorker.schedule(context);
        }
    }
}