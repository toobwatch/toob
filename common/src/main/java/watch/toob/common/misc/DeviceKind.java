package watch.toob.common.misc;

import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;

public final class DeviceKind {
    private static Boolean sTouch;

    private DeviceKind() {
    }

    public static boolean isTouch(Context context) {
        if (sTouch == null) {
            PackageManager packages = context.getPackageManager();
            UiModeManager mode = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
            boolean television = packages.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                    || packages.hasSystemFeature("amazon.hardware.fire_tv")
                    || packages.hasSystemFeature("android.hardware.type.television")
                    || mode != null && mode.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
            sTouch = !television && packages.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
        }

        return sTouch;
    }

    public static boolean isTablet(Context context) {
        return context.getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }
}
