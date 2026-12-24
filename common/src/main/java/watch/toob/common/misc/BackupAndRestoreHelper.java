package watch.toob.common.misc;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build.VERSION;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.OpenableColumns;

import watch.toob.sharedutils.helpers.DateHelper;
import watch.toob.sharedutils.helpers.FileHelpers;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.R;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.settings.BackupSettingsPresenter;
import watch.toob.common.misc.MotherActivity.OnResult;
import watch.toob.common.prefs.GeneralData;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class BackupAndRestoreHelper implements OnResult {
    public static final String BACKUP_FOLDER_NAME = "TOOBBackup";
    private static final String TAG = BackupAndRestoreHelper.class.getSimpleName();
    private static final String CONTENT_DIR = "content";
    private static final int REQ_PICK_FILES = 1001;
    private final Context mContext;
    private Runnable mOnSuccess;
    private final String[] mPreferredFileManagers = {
            "com.ghisler.android.TotalCommander",
            "com.lonelycatgames.Xplore",
            "com.alphainventor.filemanager",
            "pl.solidexplorer2"
    };

    public BackupAndRestoreHelper(Context context) {
        mContext = context;
    }

    public void exportAppMediaFolder() {
        File mediaDir = FileHelpers.getExternalMediaDirectory(mContext);
        File dataDir = new File(mediaDir, "data");
        if (!dataDir.exists() || FileHelpers.isEmpty(dataDir) || VERSION.SDK_INT < 29) return;

        String backupZipName = getSavedBackupZipName();

        MediaStoreFile file = new MediaStoreFile(mContext, backupZipName, BACKUP_FOLDER_NAME);
        if (!file.isWritable()) {
            backupZipName = createBackupZipNameWithTimestamp();
            getGeneralData().setBackupZipName(backupZipName);
            file = new MediaStoreFile(mContext, backupZipName, BACKUP_FOLDER_NAME);
        }

        if (!file.isWritable()) {
            deleteTimeStamp();
            backupZipName = createBackupZipNameWithTimestamp();
            getGeneralData().setBackupZipName(backupZipName);
            file = new MediaStoreFile(mContext, backupZipName, BACKUP_FOLDER_NAME);
        }

        if (file.isWritable()) {
            final File zipFile = new File(mediaDir, backupZipName);
            String packageName = mContext.getPackageName();
            ZipHelper2.zipDirectory(new File(dataDir, packageName), zipFile, "data/" + packageName + "/");

            if (zipFile.exists()) {
                file.copyFrom(zipFile);
                zipFile.delete();
                renameToNow(file);
            }
        }

    }

    private void renameToNow(MediaStoreFile file) {
        String name = mContext.getPackageName() + "_" + DateHelper.createTimestamp() + ".zip";

        try {
            if (file.renameTo(new MediaStoreFile(mContext, name, BACKUP_FOLDER_NAME))) {
                getGeneralData().setBackupZipName(name);
                getGeneralData().persistNow();
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "Can't rename the backup: %s", e.getMessage());
        }
    }

    private void openFileManager(Uri uri) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        PackageManager pm = mContext.getPackageManager();

        for (String pkg : mPreferredFileManagers) {
            Intent targeted = new Intent(intent);
            targeted.setPackage(pkg);
            if (targeted.resolveActivity(pm) != null) {
                mContext.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                mContext.startActivity(targeted);
                return;
            }
        }

        mContext.startActivity(Intent.createChooser(intent, mContext.getString(R.string.app_backup)));
    }

    public void importAppMediaFolder(Runnable onSuccess) {
        if (VERSION.SDK_INT < 19 || onSuccess == null) {
            return;
        }

        mOnSuccess = onSuccess;

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");

        ((MotherActivity) mContext).addOnResult(this);

        ((Activity) mContext).startActivityForResult(intent, REQ_PICK_FILES);
    }

    @Override
    public void onResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_PICK_FILES && resultCode == Activity.RESULT_OK) {
            if (data == null) return;

            Uri uri = data.getData();
            if (uri == null && data.getClipData() != null) {
                uri = data.getClipData().getItemAt(0).getUri();
            }

            receiveZip(uri, () -> mOnSuccess.run(), () -> {});
        }
    }

    public void handleIncomingZip(Intent intent, Runnable onReceived) {
        Uri zipUri = null;

        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
            zipUri = intent.getData();
        } else if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            zipUri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        }

        receiveZip(zipUri, () -> BackupSettingsPresenter.instance(mContext).showLocalRestoreDialogApi30(), onReceived);
    }

    private void receiveZip(Uri zipUri, Runnable onSuccess, Runnable onReceived) {
        Handler handler = new Handler(Looper.getMainLooper());

        new Thread(() -> {
            File dataDir = readZip(zipUri);

            handler.post(() -> {
                if (dataDir != null) {
                    showImportDialog(dataDir, onSuccess);
                } else {
                    MessageHelpers.showLongMessage(mContext, R.string.toob_backup_unreadable);
                }

                onReceived.run();
            });
        }, "toob-import").start();
    }

    private void showImportDialog(File dataDir, Runnable onSuccess) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(mContext);
        String title = mContext.getString(R.string.toob_backup_import_question);
        boolean[] isConfirmed = {false};

        List<OptionItem> options = new ArrayList<>();
        options.add(UiOptionItem.from(mContext.getString(R.string.cancel), option -> dialog.goBack()));
        options.add(UiOptionItem.from(mContext.getString(R.string.btn_confirm), option -> {
            isConfirmed[0] = true;
            dialog.goBack();
            importInBackground(dataDir, onSuccess);
        }));

        dialog.appendStringsCategory(title, options);
        dialog.showDialog(title, () -> {
            if (!isConfirmed[0]) {
                new Thread(() -> deleteStaging(dataDir), "toob-import").start();
            }
        });
    }

    private void importInBackground(File dataDir, Runnable onSuccess) {
        Handler handler = new Handler(Looper.getMainLooper());

        new Thread(() -> {
            boolean success = importDataDir(dataDir);
            deleteStaging(dataDir);

            handler.post(() -> {
                if (success) {
                    onSuccess.run();
                } else {
                    MessageHelpers.showLongMessage(mContext, R.string.toob_restore_failed);
                }
            });
        }, "toob-import").start();
    }

    private File readZip(Uri zipUri) {
        if (zipUri == null) {
            return null;
        }

        synchronized (BackupFiles.LOCK) {
            File staging = null;

            try {
                for (File file : BackupFiles.list(mContext.getNoBackupFilesDir())) {
                    if (file.getName().startsWith("toob_import_")) {
                        FileHelpers.delete(file);
                    }
                }

                staging = BackupFiles.createStaging(mContext, "import_" + SystemClock.elapsedRealtime());
                File zipFile = new File(staging, "import.zip");
                InputStream source = mContext.getContentResolver().openInputStream(zipUri);

                if (source == null) {
                    throw new IOException("Can't open the file");
                }

                BackupFiles.copy(source, zipFile, BackupFiles.MAX_SIZE_BYTES);

                return unpackZip(zipFile, staging);
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "Can't read the backup: %s", e.getMessage());
                FileHelpers.delete(staging);
                return null;
            }
        }
    }

    private File unpackZip(File zipFile, File staging) throws IOException {
        File content = new File(staging, CONTENT_DIR);
        BackupFiles.makeDir(content);
        ZipHelper2.unzip(zipFile, content, BackupFiles.MAX_SIZE_BYTES);

        File dataDir = new File(content, "data");

        if (!dataDir.isDirectory()) {
            dataDir = content;
        }

        boolean hasBackup = false;

        for (File appDir : BackupFiles.list(dataDir)) {
            if (BackupFiles.isBackup(appDir)) {
                hasBackup = true;
            } else {
                FileHelpers.delete(appDir);
            }
        }

        if (!hasBackup) {
            throw new IOException("There is no backup inside");
        }

        return dataDir;
    }

    private boolean importDataDir(File dataDir) {
        synchronized (BackupFiles.LOCK) {
            try {
                BackupFiles.replaceDir(mContext, dataDir, new File(FileHelpers.getExternalMediaDirectory(mContext), "data"));
                return true;
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "Can't import the backup: %s", e.getMessage());
                return false;
            }
        }
    }

    private void deleteStaging(File dataDir) {
        FileHelpers.delete(CONTENT_DIR.equals(dataDir.getName()) ? dataDir.getParentFile() : dataDir.getParentFile().getParentFile());
    }

    public boolean importZip(File zipFile) {
        synchronized (BackupFiles.LOCK) {
            File staging = null;

            try {
                staging = BackupFiles.createStaging(mContext, "import_folder");

                return importDataDir(unpackZip(zipFile, staging));
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "Can't unpack the backup: %s", e.getMessage());
                return false;
            } finally {
                FileHelpers.delete(staging);
            }
        }
    }

    private void copyUriToDir(Uri uri, File targetDir) {
        try {
            String fileName = getFileName(uri);
            if (fileName == null) fileName = "imported_" + DateHelper.createTimestamp();

            File outFile = new File(targetDir, fileName);

            InputStream in = mContext.getContentResolver().openInputStream(uri);
            OutputStream out = new FileOutputStream(outFile);

            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }

            in.close();
            out.close();

        } catch (Exception e) {
            e.printStackTrace();
            throw new IllegalStateException("Failed to copyUriToDir", e);
        }
    }

    private String getFileName(Uri uri) {
        Cursor cursor = mContext.getContentResolver().query(uri, null, null, null, null);
        if (cursor != null) {
            int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
            cursor.moveToFirst();
            String name = cursor.getString(nameIndex);
            cursor.close();
            return name;
        }
        return null;
    }

    private GeneralData getGeneralData() {
        return GeneralData.instance(mContext);
    }
    
    private String createBackupZipNameWithTimestamp() {
        return mContext.getPackageName() + "_" + getTimeStamp() + ".zip";
    }

    private String getTimeStamp() {
        File timestampFile = getTimestampFile();
        if (timestampFile.exists()) {
            return FileHelpers.getFileContents(timestampFile);
        }

        String timestamp = DateHelper.createTimestamp();
        FileHelpers.stringToFile(timestamp, timestampFile);
        return timestamp;
    }

    private void deleteTimeStamp() {
        File timestampFile = getTimestampFile();
        if (timestampFile.exists()) {
            timestampFile.delete();
        }
    }

    private File getTimestampFile() {
        File mediaDir = FileHelpers.getExternalMediaDirectory(mContext);
        File timestampFile = new File(mediaDir, "timestamp.txt");
        return timestampFile;
    }

    private String getSavedBackupZipName() {
        String oldBackupZipName = getGeneralData().getBackupZipName();
        if (oldBackupZipName == null || !oldBackupZipName.endsWith(".zip")) {
            oldBackupZipName = createBackupZipNameWithTimestamp();
            getGeneralData().setBackupZipName(oldBackupZipName);
        }
        return oldBackupZipName;
    }
}
