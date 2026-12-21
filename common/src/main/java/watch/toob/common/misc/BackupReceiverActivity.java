package watch.toob.common.misc;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build.VERSION;
import android.os.Bundle;

import androidx.annotation.NonNull;

import watch.toob.sharedutils.helpers.AppInfoHelpers;
import watch.toob.sharedutils.helpers.PermissionHelpers;

public class BackupReceiverActivity extends Activity {
    private BackupAndRestoreHelper mRestoreHelper;
    private Runnable mPendingHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mRestoreHelper = new BackupAndRestoreHelper(this);

        if (PermissionHelpers.hasStoragePermissions(this) || AppInfoHelpers.getRealSdkVersion(this) > 29) {
            restoreData();
            finish();
        } else {
            mPendingHandler = this::restoreData;
            PermissionHelpers.verifyStoragePermissions(this);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        mRestoreHelper.handleIncomingZip(intent);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == PermissionHelpers.REQUEST_EXTERNAL_STORAGE) {
            if (grantResults.length >= 1 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (mPendingHandler != null) {
                    mPendingHandler.run();
                    mPendingHandler = null;
                }
            }
            finish();
        }
    }

    private void restoreData() {
        mRestoreHelper.handleIncomingZip(getIntent());
    }
}
