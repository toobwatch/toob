package watch.toob.common.autoframerate;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import watch.toob.common.exoplayer.selector.FormatItem;

public class ModeSyncManager {
    private static ModeSyncManager sInstance;
    private FormatItem mFormatItem;
    private AutoFrameRateHelper mFrameRateHelper;

    private ModeSyncManager() {
    }

    public static ModeSyncManager instance() {
        if (sInstance == null) {
            sInstance = new ModeSyncManager();
        }

        return sInstance;
    }

    public void save(FormatItem formatItem) {
        mFormatItem = formatItem;
    }

    public void restore(Activity activity) {
        if (mFrameRateHelper == null) {
            return;
        }

        new Handler(Looper.myLooper()).postDelayed(() -> applyAfr(activity), 1_000);
    }

    private void applyAfr(Activity activity) {
        if (mFormatItem != null) {
            mFrameRateHelper.apply(activity, mFormatItem);
        } else {
        }
    }

    public void setAfrHelper(AutoFrameRateHelper frameRateHelper) {
        mFrameRateHelper = frameRateHelper;
    }
}
