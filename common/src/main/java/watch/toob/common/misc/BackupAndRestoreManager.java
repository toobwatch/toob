package watch.toob.common.misc;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build.VERSION;
import android.os.Environment;
import android.os.Handler;

import watch.toob.sharedutils.helpers.FileHelpers;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.sharedutils.helpers.PermissionHelpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.prefs.SharedPreferencesBase;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.common.R;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.utils.Utils;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.reactivex.disposables.Disposable;

public class BackupAndRestoreManager implements MotherActivity.OnPermissions {
    private static final String TAG = BackupAndRestoreManager.class.getSimpleName();
    private static final String BACKUP_DIR_NAME = BackupFiles.BACKUP_DIR;
    private final Context mContext;
    private static final String SHARED_PREFS_SUBDIR = BackupFiles.SHARED_PREFS_DIR;
    private static final String FILES_SUBDIR = BackupFiles.FILES_DIR;
    private static final String PREFERENCES_SUFFIX = "_preferences.xml";
    private final File mSharedPrefsDir;
    private final File mFilesDir;
    private final List<File> mBackupDirs;
    private final BackupAndRestoreHelper mHelper;
    private final boolean mForceApi30;
    private Runnable mPendingHandler;
    private Disposable mZipAction;

    public interface OnBackupDone {
        void onBackupDone(boolean success);
    }

    public interface OnBackupNames {
        void onBackupNames(List<String> backupNames);
    }

    public BackupAndRestoreManager(Context context) {
        this(context, false);
    }

    public BackupAndRestoreManager(Context context, boolean forceApi30) {
        mContext = context;
        mForceApi30 = forceApi30;

        mHelper = new BackupAndRestoreHelper(context);

        mSharedPrefsDir = new File(mContext.getApplicationInfo().dataDir, SHARED_PREFS_SUBDIR);
        mFilesDir = FileHelpers.getFilesDir(context);

        mBackupDirs = new ArrayList<>();
    }

    private void initBackupDirs() {
        if (!mBackupDirs.isEmpty()) {
            return;
        }

        File externalDir = getExternalStorageDirectory();
        mBackupDirs.add(createBackupDir(new File(externalDir, String.format("data/%s", mContext.getPackageName()))));

        File dataDir = new File(externalDir, "data");

        if (!dataDir.exists()) {
            dataDir.mkdirs();
        }

        File[] appDirs = dataDir.listFiles();

        if (appDirs == null) {
            return;
        }

        for (File appDir : appDirs) {
            File backupDir = createBackupDir(appDir);
            if (!mBackupDirs.contains(backupDir)) {
                mBackupDirs.add(backupDir);
            }
        }
    }

    private File createBackupDir(File appDir) {
        return new File(appDir, BACKUP_DIR_NAME);
    }

    private File getExternalStorageDirectory() {
        File result;

        if (hasAccessOnlyToAppFolders()) {
            result = FileHelpers.getExternalMediaDirectory(mContext);
        } else {
            result = Environment.getExternalStorageDirectory();
        }

        return result;
    }

    public void checkPermAndRestore() {
        List<String> backupNames = getBackupNames();

        if (!backupNames.isEmpty()) {
            checkPermAndRestore(backupNames.get(0));
        }
    }

    public void checkPermAndRestore(String backupName) {
        if (backupName == null) {
            return;
        }

        if (FileHelpers.isExternalStorageReadable()) {
            if (hasStoragePermissions(mContext)) {
                runRestore(backupName);
            } else {
                mPendingHandler = () -> runRestore(backupName);
                verifyStoragePermissionsAndReturn();
            }
        }
    }

    public void checkPermAndBackup() {
        checkPermAndBackup(success -> {});
    }

    public void checkPermAndBackup(OnBackupDone callback) {
        if (!FileHelpers.isExternalStorageWritable()) {
            callback.onBackupDone(false);
            return;
        }

        if (hasStoragePermissions(mContext)) {
            runBackup(callback);
        } else {
            mPendingHandler = () -> runBackup(callback);
            verifyStoragePermissionsAndReturn();
        }
    }

    private void runBackup(OnBackupDone callback) {
        Handler handler = new Handler(mContext.getMainLooper());
        new Thread(() -> {
            boolean success;
            try {
                success = backupData();
            } catch (RuntimeException e) {
                Log.e(TAG, "Backup failed: %s", e.getMessage());
                success = false;
            }
            boolean result = success;
            handler.post(() -> callback.onBackupDone(result));
        }, "toob-backup").start();
    }

    public boolean backupData() {
        Log.d(TAG, "App has been updated or installed. Doing data backup...");

        File currentBackup = getBackup();

        if (currentBackup == null || !hasStoragePermissions(mContext)) {
            Log.d(TAG, "Oops. Backup location not writable.");
            return false;
        }

        SharedPreferencesBase.awaitWrites();

        synchronized (BackupFiles.LOCK) {
            try {
                backupToDir(currentBackup);
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "Can't write the backup: %s", e.getMessage());
                return false;
            }
        }

        if (hasAccessOnlyToAppFolders()) {
            mHelper.exportAppMediaFolder();
        } else {
            RxHelper.disposeActions(mZipAction);
            mZipAction = RxHelper.runAsync(this::saveDataToZip);
        }

        return !FileHelpers.isEmpty(new File(currentBackup, SHARED_PREFS_SUBDIR));
    }

    private void backupToDir(File target) throws IOException {
        File staging = BackupFiles.createStaging(mContext, "backup");
        File sharedPrefsDir = new File(staging, SHARED_PREFS_SUBDIR);
        File filesDir = new File(staging, FILES_SUBDIR);

        try {
            BackupFiles.makeDir(sharedPrefsDir);

            for (File file : BackupFiles.list(mSharedPrefsDir)) {
                if (BackupFiles.isBackupPrefs(file)) {
                    File complete = new File(file.getPath() + ".bak");
                    BackupFiles.copyFile(complete.isFile() ? complete : file, new File(sharedPrefsDir, file.getName()));
                }
            }

            copyDataDirs(mFilesDir, filesDir);

            if (!BackupSecrets.remove(sharedPrefsDir, filesDir)) {
                throw new IOException("Can't remove the account data");
            }

            BackupFiles.replaceDir(mContext, staging, target);
        } finally {
            FileHelpers.delete(staging);
        }
    }

    private void copyDataDirs(File source, File target) throws IOException {
        BackupFiles.makeDir(target);

        for (String name : Utils.BACKUP_DIRS) {
            File dir = new File(source, name);

            if (!dir.isDirectory()) {
                continue;
            }

            File targetDir = new File(target, name);
            BackupFiles.makeDir(targetDir);

            for (File file : BackupFiles.list(dir)) {
                if (file.isFile() && !file.getName().endsWith(".tmp")) {
                    BackupFiles.copyFile(file, new File(targetDir, file.getName()));
                }
            }
        }
    }

    private void runRestore(String backupName) {
        Handler handler = new Handler(mContext.getMainLooper());

        new Thread(() -> {
            SharedPreferencesBase.awaitWrites();
            SharedPreferencesBase.setWriteLocked(true);
            boolean success = restoreData(backupName);
            boolean hasAccounts = success && BackupSecrets.hasAccounts(mFilesDir);

            handler.post(() -> {
                if (!success) {
                    SharedPreferencesBase.setWriteLocked(false);
                    MessageHelpers.showLongMessage(mContext, R.string.toob_restore_failed);
                    return;
                }

                if (hasAccounts) {
                    MessageHelpers.showMessage(mContext, R.string.toob_restore_done_restart);
                } else {
                    MessageHelpers.showLongMessage(mContext, R.string.toob_restore_done_signin);
                }

                Utils.restartTheAppUnsaved(mContext, hasAccounts ? 1_500 : 3_000);
            });
        }, "toob-restore").start();
    }

    private boolean restoreData(String backupName) {
        Log.d(TAG, "Restoring data...");

        synchronized (BackupFiles.LOCK) {
            BackupFiles.putBackAll(mContext);

            File currentBackup = getBackupCheck(backupName);

            if (currentBackup == null) {
                return false;
            }

            File staging = null;

            try {
                staging = BackupFiles.createStaging(mContext, "restore");
                File sharedPrefsDir = new File(staging, SHARED_PREFS_SUBDIR);
                File filesDir = new File(staging, FILES_SUBDIR);

                copySharedPrefs(new File(currentBackup, SHARED_PREFS_SUBDIR), sharedPrefsDir);
                copyDataDirs(new File(currentBackup, FILES_SUBDIR), filesDir);

                if (!BackupSecrets.keepCurrent(filesDir, mFilesDir)) {
                    throw new IOException("Can't keep the current passwords");
                }

                replaceData(sharedPrefsDir, filesDir);

                return true;
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "Can't restore the backup: %s", e.getMessage());
                return false;
            } finally {
                FileHelpers.delete(staging);
            }
        }
    }

    private void copySharedPrefs(File source, File target) throws IOException {
        BackupFiles.makeDir(target);

        String currentName = mContext.getPackageName() + PREFERENCES_SUFFIX;
        boolean isEmpty = true;

        for (File file : BackupFiles.list(source)) {
            if (!BackupFiles.isBackupPrefs(file)) {
                continue;
            }

            String name = file.getName();

            if (name.endsWith(PREFERENCES_SUFFIX) && !name.equals(currentName)) {
                if (new File(source, currentName).isFile()) {
                    continue;
                }

                name = currentName;
            }

            String text = FileHelpers.getFileContents(file);

            if (text == null || !Helpers.endsWithAny(text.trim(), "</map>", "<map />", "<map/>")) {
                throw new IOException("The backup is damaged: " + file.getName());
            }

            BackupFiles.copyFile(file, new File(target, name));
            isEmpty = false;
        }

        if (isEmpty) {
            throw new IOException("The backup is empty");
        }
    }

    private void replaceData(File sharedPrefsDir, File filesDir) throws IOException {
        File previousDir = BackupFiles.createStaging(mContext, "previous");
        List<File[]> moved = new ArrayList<>();
        List<File> added = new ArrayList<>();

        try {
            File previousPrefsDir = new File(previousDir, SHARED_PREFS_SUBDIR);

            BackupFiles.makeDir(mSharedPrefsDir);
            BackupFiles.makeDir(previousPrefsDir);

            for (File file : BackupFiles.list(mSharedPrefsDir)) {
                if (Helpers.endsWithAny(file.getName().replace(".xml.bak", ".xml"), Utils.BACKUP_PREFS)) {
                    move(file, new File(previousPrefsDir, file.getName()), moved);
                }
            }

            addAll(sharedPrefsDir, mSharedPrefsDir, added);

            for (File dir : BackupFiles.list(filesDir)) {
                File targetDir = new File(mFilesDir, dir.getName());
                File previousFilesDir = new File(previousDir, FILES_SUBDIR + "/" + dir.getName());

                BackupFiles.makeDir(targetDir);
                BackupFiles.makeDir(previousFilesDir);

                for (File file : BackupFiles.list(dir)) {
                    File current = new File(targetDir, file.getName());

                    if (current.exists()) {
                        move(current, new File(previousFilesDir, file.getName()), moved);
                    }
                }

                addAll(dir, targetDir, added);
            }
        } catch (IOException | RuntimeException e) {
            if (undo(moved, added)) {
                FileHelpers.delete(previousDir);
            }

            throw e;
        }

        FileHelpers.delete(previousDir);
    }

    private void addAll(File source, File target, List<File> added) throws IOException {
        for (File file : BackupFiles.list(source)) {
            File current = new File(target, file.getName());

            if (!file.renameTo(current)) {
                throw new IOException("Can't move " + file.getName());
            }

            added.add(current);
        }
    }

    private void move(File source, File target, List<File[]> moved) throws IOException {
        if (!source.renameTo(target)) {
            throw new IOException("Can't move " + source.getName());
        }

        moved.add(new File[] {source, target});
    }

    private boolean undo(List<File[]> moved, List<File> added) {
        boolean success = true;

        for (File file : added) {
            file.delete();
        }

        for (File[] pair : moved) {
            success &= pair[1].renameTo(pair[0]);
        }

        return success;
    }

    private void verifyStoragePermissionsAndReturn() {
        if (mContext instanceof MotherActivity) {
            ((MotherActivity) mContext).addOnPermissions(this);

            PermissionHelpers.verifyStoragePermissions(mContext);
        }
    }

    private File getBackup() {
        File currentBackup = null;

        for (File backupDir : getBackupDirs()) {
            currentBackup = backupDir;
            break;
        }

        return currentBackup;
    }

    private File getBackupCheck(String backupName) {
        File currentBackup = null;

        for (File backupDir : getBackupDirs()) {
            File parentFile = backupDir.getParentFile();

            if (parentFile == null) {
                continue;
            }

            if (backupDir.exists() && Helpers.equals(parentFile.getName(), backupName)) {
                currentBackup = backupDir;
                break;
            }
        }

        return currentBackup;
    }

    private File getBackupCheck() {
        for (File backupDir : getBackupDirs()) {
            if (backupDir.exists()) {
                return backupDir.getParentFile();
            }
        }

        return null;
    }

    @Override
    public void onPermissions(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == PermissionHelpers.REQUEST_EXTERNAL_STORAGE) {
            if (grantResults.length >= 1 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "REQUEST_EXTERNAL_STORAGE permission has been granted");

                if (mPendingHandler != null) {
                    mPendingHandler.run();
                    mPendingHandler = null;
                }
            }
        }
    }

    public String getBackupRootPath() {
        if (hasAccessOnlyToAppFolders() && VERSION.SDK_INT > 29) {
            String backupZipName = GeneralData.instance(mContext).getBackupZipName();
            backupZipName = backupZipName != null ? "/" + backupZipName : "";
            return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS).getAbsolutePath()
                    + "/" + BackupAndRestoreHelper.BACKUP_FOLDER_NAME + backupZipName;
        }

        return getRestoreRootPath();
    }

    public String getRestoreRootPath() {
        if (hasAccessOnlyToAppFolders()) {
            return getExternalStorageDirectory().toString();
        }

        return String.format("%s/data", getExternalStorageDirectory());
    }

    public void getBackupNames(OnBackupNames callback) {
        if (FileHelpers.isExternalStorageReadable()) {
            if (hasStoragePermissions(mContext)) {
                loadBackupNames(callback);
            } else {
                mPendingHandler = () -> loadBackupNames(callback);
                verifyStoragePermissionsAndReturn();
            }
        }
    }

    private void loadBackupNames(OnBackupNames callback) {
        Handler handler = new Handler(mContext.getMainLooper());

        new Thread(() -> {
            synchronized (BackupFiles.LOCK) {
                BackupFiles.putBackAll(mContext);
            }

            if (hasAccessOnlyToAppFolders()) {
                unpackBackupZip();
            }

            synchronized (mBackupDirs) {
                mBackupDirs.clear();
            }

            List<String> names = getBackupNames();

            handler.post(() -> callback.onBackupNames(names));
        }, "toob-backups").start();
    }

    private List<String> getBackupNames() {
        List<String> names = new ArrayList<>();

        for (File backupDir : getBackupDirs()) {
            File parentFile = backupDir.getParentFile();

            if (parentFile == null) {
                continue;
            }

            if (backupDir.exists()) {
                names.add(parentFile.getName());
            }
        }

        return names;
    }

    private List<File> getBackupDirs() {
        synchronized (mBackupDirs) {
            initBackupDirs();

            return new ArrayList<>(mBackupDirs);
        }
    }

    private boolean hasStoragePermissions(Context context) {
        return hasAccessOnlyToAppFolders() || PermissionHelpers.hasStoragePermissions(context);
    }

    public boolean hasBackup() {
        return getBackupCheck() != null;
    }

    private boolean hasAccessOnlyToAppFolders() {
        return mForceApi30 || (VERSION.SDK_INT >= 30 && !PermissionHelpers.hasStoragePermissions(mContext));
    }

    private void saveDataToZip() {
        File mediaDir = getExternalStorageDirectory();
        File dataDir = new File(mediaDir, "data");
        if (dataDir.exists()) {
            File zipFile = new File(mediaDir,  "TOOBBackup.zip");
            String packageName = mContext.getPackageName();
            ZipHelper2.zipDirectory(new File(dataDir, packageName), zipFile, "data/" + packageName + "/");
        }
    }

    private void saveDataToZip(File currentBackup) {
        if (!FileHelpers.isEmpty(currentBackup)) {
            File source = currentBackup.getParentFile();
            if (source != null) {
                File zipFile = new File(source.getParentFile(), source.getName() + ".zip");
                ZipHelper2.zipDirectory(source, zipFile);
            }
        }
    }

    private void unpackBackupZip() {
        File[] files = FileHelpers.getExternalMediaDirectory(mContext).listFiles();
        if (files != null) {
            Arrays.sort(files, (first, second) -> Long.compare(first.lastModified(), second.lastModified()));

            for (File file : files) {
                if (file.getName().endsWith(".zip") && mHelper.importZip(file)) {
                    file.delete();
                }
            }
        }
    }
}
