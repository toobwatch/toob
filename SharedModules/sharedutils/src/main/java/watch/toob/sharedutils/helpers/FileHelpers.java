package watch.toob.sharedutils.helpers;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.Uri;
import android.os.Build.VERSION;
import android.os.Environment;
import android.text.TextUtils;

import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import watch.toob.sharedutils.mylogger.Log;
import org.apache.commons.io.IOUtils;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.SequenceInputStream;
import java.nio.charset.Charset;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public class FileHelpers {
    private static final String TAG = FileHelpers.class.getSimpleName();

    public static File getDownloadDir(Context context) {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
    }

    public static File getCacheDir(Context context) {
        if (context == null) {
            return null;
        }

        return context.getCacheDir();
    }

    public static File getExternalCacheDir(Context context) {
        if (context == null) {
            return null;
        }

        File cacheDir = context.getExternalCacheDir();

        if (cacheDir == null || !cacheDir.canWrite()) {
            cacheDir = getExternalStorageDirectory("cache");
        }

        return cacheDir;
    }

    public static File getFilesDir(Context context) {
        if (context == null) {
            return null;
        }

        return context.getFilesDir();
    }

    public static File getExternalFilesDir(Context context) {
        if (context == null) {
            return null;
        }

        File filesDir = context.getExternalFilesDir(null);

        if (filesDir == null || !filesDir.canWrite()) {
            filesDir = getExternalStorageDirectory("files");
        }

        return filesDir;
    }

    public static File getExternalMediaDirectory(Context context) {
        File result = null;

        if (VERSION.SDK_INT >= 21) {
            File[] dirs = context.getExternalMediaDirs();
            if (dirs != null && dirs.length > 0) {
                result = dirs[0];
            }
        }

        if (result == null) {
            result = new File(
                    Environment.getExternalStorageDirectory(),
                    "Android/media/" + context.getPackageName()
            );
        }

        if (!result.exists()) {
            result.mkdirs();
        }

        return result;
    }

    private static File getExternalStorageDirectory(String subdir) {
        if (TextUtils.isEmpty(subdir)) {
            return null;
        }

        File rootDir = Environment.getExternalStorageDirectory();

        if (rootDir == null || !rootDir.canWrite()) {
            return null;
        }

        File storagePath = new File(rootDir, subdir);

        if (!storagePath.exists()) {
            storagePath.mkdirs();
        }

        return storagePath;
    }

    public static void checkCachePermissions(Context context) {
        if (VERSION.SDK_INT > 23) {
            return;
        }

        File cacheDir = null;

        try {
            cacheDir = context.getExternalCacheDir();
        } catch (ArrayIndexOutOfBoundsException e) {
            e.printStackTrace();
        }

        if (cacheDir == null || !cacheDir.canWrite()) {
            cacheDir = Environment.getExternalStorageDirectory();

            if (cacheDir == null || !cacheDir.canWrite()) {
                PermissionHelpers.verifyStoragePermissions(context);
            }
        }
    }

    public static File getBackupDir(Context context) {
        return new File(Environment.getExternalStorageDirectory(), String.format("data/%s", context.getPackageName()));
    }

    public static boolean isEmpty(File dir) {
        return dir == null || listFileTree(dir).isEmpty();
    }

    public static Collection<File> listFileTree(File dir) {
        Set<File> fileTree = new HashSet<>();

        if (dir == null) {
            return fileTree;
        }

        File[] files = dir.listFiles();

        if (files == null) {
            return fileTree;
        }

        for (File entry : files) {
            if (entry.isFile()) {
                fileTree.add(entry);
            } else {
                fileTree.addAll(listFileTree(entry));
            }
        }

        return fileTree;
    }

    public static void deleteCache(Context context) {
        deleteContent(getCacheDir(context));
        deleteContent(getExternalCacheDir(context));
    }

    public static boolean delete(String filePath) {
        return filePath != null && delete(new File(filePath));
    }

    public static boolean delete(File sourceLocation) {
        return deleteRecursive(sourceLocation, true);
    }

    public static boolean deleteContent(File sourceLocation) {
        return deleteRecursive(sourceLocation, false);
    }

    private static boolean deleteRecursive(File sourceLocation, boolean deleteRoot) {
        return deleteRecursive(sourceLocation, deleteRoot, 0);
    }

    private static boolean deleteRecursive(File sourceLocation, boolean deleteRoot, int level) {
        if (sourceLocation != null && sourceLocation.isDirectory()) {
            String[] children = sourceLocation.list();
            if (children != null && level < 10) {
                for (String child : children) {
                    boolean success = deleteRecursive(new File(sourceLocation, child), true, level + 1);
                    if (!success) {
                        return false;
                    }
                }
            }
            return !deleteRoot || deleteSafe(sourceLocation);
        } else if (sourceLocation != null && sourceLocation.isFile()) {
            return deleteSafe(sourceLocation);
        } else {
            return false;
        }
    }

    private static boolean deleteSafe(File file) {
        try {
            return file.delete();
        } catch (Exception ex) {
            return true;
        }
    }

    public static void deleteByPrefix(File directory, String prefix) {
        if (directory == null) {
            return;
        }

        File[] files = directory.listFiles();

        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file != null && file.isDirectory()) {
                deleteByPrefix(file, prefix);
            } else if (file != null && file.isFile() && file.getName().startsWith(prefix)) {
                file.delete();
            }
        }
    }

    public interface CopyFiler {
        boolean filter(File fileName);
    }

    public static void copy(File sourceLocation, File targetLocation) {
        copy(sourceLocation, targetLocation, null, null);
    }

    public static void copy(File sourceLocation, File targetLocation, CopyFiler fileFiler, CopyFiler dirFiler) {
        copyRecursive(sourceLocation, targetLocation, fileFiler, dirFiler, sourceLocation);
    }

    private static void copyRecursive(File sourceLocation, File targetLocation, CopyFiler fileFiler, CopyFiler dirFiler, File rootLocation) {
        boolean isRoot = false;

        if (rootLocation.isDirectory()) {
            isRoot = Helpers.equals(sourceLocation.isDirectory() ? sourceLocation : sourceLocation.getParentFile(), rootLocation);
        }

        if (sourceLocation.isDirectory()) {
            if (isRoot || dirFiler == null || dirFiler.filter(sourceLocation)) {
                copyDirectory(sourceLocation, targetLocation, fileFiler, dirFiler, rootLocation);
            }
        } else {
            try {
                if ((dirFiler == null || !isRoot) && (fileFiler == null || fileFiler.filter(sourceLocation))) {
                    copyFile(sourceLocation, targetLocation);
                }
            } catch (IOException e) {
                Log.e(TAG, "Unable to copy: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    public static void copy(InputStream source, File destination) {
        if (destination.getParentFile() != null && !destination.getParentFile().exists()) {
            destination.getParentFile().mkdirs();
        }

        try {
            IOUtils.copy(source, new FileOutputStream(destination));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void copyDirectory(File source, File target, CopyFiler fileFiler, CopyFiler dirFiler, File rootLocation) {
        if (!target.exists()) {
            target.mkdirs();
        }

        String[] list = source.list();

        if (list == null) {
            Log.w(TAG, "Seems that read permissions not granted for file: " + source.getAbsolutePath());
            return;
        }

        for (String f : list) {
            copyRecursive(new File(source, f), new File(target, f), fileFiler, dirFiler, rootLocation);
        }
    }

    private static void copyFile(File source, File target) throws IOException {
        try (
                InputStream in = new FileInputStream(source);
                OutputStream out = new FileOutputStream(target)
        ) {
            byte[] buf = new byte[1024];
            int length;
            while ((length = in.read(buf)) > 0) {
                out.write(buf, 0, length);
            }
        }
    }

    public static boolean streamToFile(InputStream is, File destination) {
        if (is == null || destination == null) {
            return false;
        }

        FileOutputStream fos = null;
        File tempFile = new File(destination.getPath() + ".tmp");
        boolean written = false;

        try {
            if (destination.getParentFile() != null) {
                destination.getParentFile().mkdirs();
            }

            fos = new FileOutputStream(tempFile);

            byte[] buffer = new byte[1024];
            int len1;
            while ((len1 = is.read(buffer)) != -1) {
                fos.write(buffer, 0, len1);
            }

            fos.flush();
            fos.getFD().sync();
            written = true;
        } catch (FileNotFoundException ex) {
            Log.e(TAG, "Open file failed: Seemed EACCES (Permission denied): %s", ex.getMessage());
        } catch (IOException ex) {
            ex.printStackTrace();
            Log.e(TAG, ex.getMessage());
        } finally {
            closeStream(fos);
            closeStream(is);
        }

        if (!written) {
            tempFile.delete();
            return false;
        }

        if (!tempFile.renameTo(destination)) {
            destination.delete();

            if (!tempFile.renameTo(destination)) {
                Log.e(TAG, "Unable to rename %s to %s", tempFile.getName(), destination.getName());
                tempFile.delete();
                return false;
            }
        }

        return true;
    }

    public static boolean stringToFile(String is, File destination) {
        return streamToFile(toStream(is), destination);
    }

    public static String toString(InputStream in) {
        try {
            int bufsize = 8196;
            char[] cbuf = new char[bufsize];
            StringBuilder buf = new StringBuilder(bufsize);
            InputStreamReader reader = new InputStreamReader(in, "UTF-8");

            int readBytes;
            while ((readBytes = reader.read(cbuf, 0, bufsize)) != -1) {
                buf.append(cbuf, 0, readBytes);
            }

            return buf.toString();
        } catch (IOException e) {
            e.printStackTrace();
            Log.e(TAG, e.getMessage());
        }

        return null;
    }

    public static InputStream toStream(String content) {
        if (content == null) {
            return null;
        }

        return new ByteArrayInputStream(content.getBytes(Charset.forName("UTF8")));
    }

    public static void closeStream(Closeable fos) {
        try {
            if (fos != null) {
                fos.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Nullable
    public static Uri getFileUri(Context context, String filePath) {
        if (VERSION.SDK_INT >= 24) {
            try {
                return FileProvider.getUriForFile(context, context.getApplicationContext().getPackageName() + ".update_provider", new File(filePath));
            } catch (IllegalArgumentException e) {
                return null;
            }
        } else {
            return Uri.fromFile(setReadable(new File(filePath)));
        }
    }

    @SuppressLint("SetWorldReadable")
    private static File setReadable(File file) {
        file.setReadable(true, false);
        return file;
    }

    public static Uri getFileUri(Context context, File filePath) {
        if (filePath == null) {
            return null;
        }

        return getFileUri(context, filePath.getAbsolutePath());
    }

    public static InputStream appendStream(InputStream first, InputStream second) {
        if (first == null && second == null) {
            return null;
        }

        if (first == null) {
            return second;
        }

        if (second == null) {
            return first;
        }

        return new SequenceInputStream(first, second);
    }

    public static boolean isExternalStorageWritable() {
        String state = Environment.getExternalStorageState();
        return Environment.MEDIA_MOUNTED.equals(state);
    }

    public static boolean isExternalStorageReadable() {
        String state = Environment.getExternalStorageState();
        return isExternalStorageWritable() || Environment.MEDIA_MOUNTED_READ_ONLY.equals(state);
    }

    public static boolean isFileExists(String path) {
        if (path == null) {
            return false;
        }

        return new File(path).exists();
    }

    public static boolean isFileExists(File path) {
        if (path == null) {
            return false;
        }

        return path.exists();
    }

    public static void ensureFileExists(File file) {
        if (file == null) {
            return;
        }

        try {
            if (!file.exists()) {
                if (file.isDirectory()) {
                    file.mkdirs();
                } else {
                    file.getParentFile().mkdirs();
                }

                file.createNewFile();
            }
        } catch (IOException e) {
            Log.d(TAG, "ensureFileExists: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public static boolean isFreshFile(String path, int freshTimeMS) {
        if (path == null) {
            return false;
        }

        File file = new File(path);

        if (!file.exists()) {
            return false;
        }

        int fileSizeKB = Integer.parseInt(String.valueOf(file.length() / 1024));

        if (fileSizeKB < 1_000) {
            return false;
        }

        return System.currentTimeMillis() - file.lastModified() < freshTimeMS;
    }

    @Nullable
    public static String getFileContents(File source) {
        if (source == null || !source.exists()) {
            return null;
        }

        String result = null;
        try {
            result = toString(new FileInputStream(source));
        } catch (FileNotFoundException e) {
            Log.e(TAG, "File not found: %s", source.getAbsolutePath());
        }
        return result;
    }

    public static long getDirSize(File dir) {
        if (dir == null) {
            return 0;
        }

        File[] files = dir.listFiles();

        if (files == null) {
            return 0;
        }

        long size = 0;
        for (File file : files) {
            if (file != null && file.isDirectory()) {
                size += getDirSize(file);
            } else if (file != null && file.isFile()) {
                size += file.length();
            }
        }
        return size;
    }
}
