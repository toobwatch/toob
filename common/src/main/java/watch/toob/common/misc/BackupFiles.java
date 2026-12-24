package watch.toob.common.misc;

import android.content.Context;

import watch.toob.sharedutils.helpers.FileHelpers;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.utils.Utils;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class BackupFiles {
    private static final String TAG = BackupFiles.class.getSimpleName();
    private static final String SAFE_PREFIX = "toob_safe_";
    private static final String SAFE_CONTENT = "content";
    private static final String SAFE_MARKER = "target.txt";
    static final Object LOCK = new Object();
    static final String BACKUP_DIR = "Backup";
    static final String SHARED_PREFS_DIR = "shared_prefs";
    static final String FILES_DIR = "files";
    static final long MAX_SIZE_BYTES = 200L * 1024 * 1024;

    private BackupFiles() {
    }

    static File createStaging(Context context, String name) throws IOException {
        File dir = new File(context.getNoBackupFilesDir(), "toob_" + name);
        FileHelpers.delete(dir);
        makeDir(dir);
        return dir;
    }

    static void makeDir(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Can't create a folder");
        }
    }

    static File[] list(File dir) throws IOException {
        File[] files = dir.listFiles();

        if (files == null) {
            throw new IOException("Can't read a folder");
        }

        return files;
    }

    static void copy(InputStream source, File target, long maxBytes) throws IOException {
        try (InputStream in = source; FileOutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            long total = 0;
            int length;

            while ((length = in.read(buffer)) != -1) {
                total += length;

                if (total > maxBytes) {
                    throw new IOException("The file is too large");
                }

                out.write(buffer, 0, length);
            }

            out.flush();
            out.getFD().sync();
        }
    }

    static void copyFile(File source, File target) throws IOException {
        copy(new FileInputStream(source), target, Long.MAX_VALUE);
    }

    static void copyTree(File source, File target) throws IOException {
        if (!source.isDirectory()) {
            copyFile(source, target);
            return;
        }

        makeDir(target);

        for (File file : list(source)) {
            copyTree(file, new File(target, file.getName()));
        }
    }

    static void replaceDir(Context context, File source, File target) throws IOException {
        File safe = getSafeDir(context, target);

        if (!putBack(safe)) {
            throw new IOException("Can't put the previous files back");
        }

        makeDir(safe);

        if (target.exists()) {
            File previous = new File(safe, SAFE_CONTENT);
            copyTree(target, previous);
            checkSame(target, previous);
        }

        File marker = new File(safe, SAFE_MARKER + ".tmp");
        copy(new ByteArrayInputStream(target.getPath().getBytes("UTF-8")), marker, Long.MAX_VALUE);

        if (!marker.renameTo(new File(safe, SAFE_MARKER))) {
            throw new IOException("Can't keep the previous files");
        }

        try {
            syncTree(source, target);
            checkSame(source, target);
        } catch (IOException | RuntimeException e) {
            putBack(safe);
            throw e;
        }

        discard(safe);
    }

    static void putBackAll(Context context) {
        File[] files = context.getNoBackupFilesDir().listFiles();

        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file.getName().startsWith(SAFE_PREFIX)) {
                putBack(file);
            }
        }
    }

    private static File getSafeDir(Context context, File target) {
        return new File(context.getNoBackupFilesDir(), SAFE_PREFIX + Integer.toHexString(target.getPath().hashCode()));
    }

    private static boolean putBack(File safe) {
        String path = FileHelpers.getFileContents(new File(safe, SAFE_MARKER));

        if (path == null || path.isEmpty()) {
            FileHelpers.delete(safe);
            return true;
        }

        File target = new File(path);
        File previous = new File(safe, SAFE_CONTENT);

        try {
            if (previous.exists()) {
                syncTree(previous, target);
                checkSame(previous, target);
            } else {
                remove(target);
            }
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "Can't put the previous files back: %s", e.getMessage());
            return false;
        }

        discard(safe);
        return true;
    }

    private static void discard(File safe) {
        FileHelpers.delete(new File(safe, SAFE_MARKER));
        FileHelpers.delete(safe);
    }

    private static void remove(File file) throws IOException {
        if (file.exists() && !FileHelpers.delete(file)) {
            throw new IOException("Can't delete " + file.getName());
        }
    }

    private static void syncTree(File source, File target) throws IOException {
        if (source.isDirectory() != target.isDirectory()) {
            remove(target);
        }

        if (!source.isDirectory()) {
            copyFile(source, target);
            return;
        }

        makeDir(target);

        for (File file : list(target)) {
            if (!new File(source, file.getName()).exists()) {
                remove(file);
            }
        }

        for (File file : list(source)) {
            syncTree(file, new File(target, file.getName()));
        }
    }

    private static void checkSame(File first, File second) throws IOException {
        if (first.isDirectory()) {
            File[] files = list(first);

            if (files.length != list(second).length) {
                throw new IOException("Some files are missing");
            }

            for (File file : files) {
                checkSame(file, new File(second, file.getName()));
            }

            return;
        }

        if (first.length() != second.length()) {
            throw new IOException("Incomplete file: " + first.getName());
        }

        try (InputStream in1 = new BufferedInputStream(new FileInputStream(first)); InputStream in2 = new BufferedInputStream(new FileInputStream(second))) {
            int value;

            while ((value = in1.read()) != -1) {
                if (value != in2.read()) {
                    throw new IOException("Damaged file: " + first.getName());
                }
            }
        }
    }

    static boolean isBackupPrefs(File file) {
        return file.isFile() && Helpers.endsWithAny(file.getName(), Utils.BACKUP_PREFS);
    }

    static boolean isBackup(File appDir) {
        File[] prefs = new File(appDir, BACKUP_DIR + "/" + SHARED_PREFS_DIR).listFiles();

        if (prefs != null) {
            for (File file : prefs) {
                if (isBackupPrefs(file)) {
                    return true;
                }
            }
        }

        return false;
    }
}
