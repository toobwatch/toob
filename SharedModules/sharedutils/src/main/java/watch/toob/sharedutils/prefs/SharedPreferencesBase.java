package watch.toob.sharedutils.prefs;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

import watch.toob.sharedutils.helpers.FileHelpers;
import watch.toob.sharedutils.mylogger.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class SharedPreferencesBase {
    private static final String TAG = SharedPreferencesBase.class.getSimpleName();
    private static final long PREF_MAX_SIZE_MB = 5;
    private static final long WRITE_TIMEOUT_MS = 5_000;
    private static final ExecutorService sWriter = Executors.newSingleThreadExecutor(task -> new Thread(task, "toob-prefs"));
    private static final Map<File, String> sWaiting = new HashMap<>();
    private static final Object sWriteLock = new Object();
    private static volatile boolean sIsWriteLocked;
    private final SharedPreferences mPrefs;
    private Context mContext;
    private Map<String, Integer> mDataHashes;

    public SharedPreferencesBase(Context context, String prefName) {
        this(context, prefName, -1, false);
    }

    public SharedPreferencesBase(Context context, String prefName, boolean limitMaxSize) {
        this(context, prefName, -1, limitMaxSize);
    }

    public SharedPreferencesBase(Context context, String prefName, int defValResId) {
        this(context, prefName, defValResId, false);
    }

    public SharedPreferencesBase(Context context) {
        this(context, null, -1, false);
    }

    public SharedPreferencesBase(Context context, int defValResId) {
        this(context, null, defValResId, false);
    }

    public SharedPreferencesBase(Context context, String prefName, int defValResId, boolean limitMaxSize) {
        if (limitMaxSize) {
            limitMaxSize(context, prefName);
        }

        setContext(context);

        if (prefName != null) {
            mPrefs = context.getSharedPreferences(prefName, Context.MODE_PRIVATE);
        } else {
            prefName = context.getPackageName() + "_preferences";
            mPrefs = PreferenceManager.getDefaultSharedPreferences(context);
        }

    }

    private void limitMaxSize(Context context, String prefName) {
        File sharedPrefs = new File(context.getApplicationInfo().dataDir, "shared_prefs" + "/" + prefName + ".xml");

        if (sharedPrefs.exists() && sharedPrefs.isFile()) {
            long sizeMB = sharedPrefs.length() / 1024 / 1024;

            if (sizeMB > PREF_MAX_SIZE_MB) {
                Log.e(TAG, "Shared preference max size exceeded. Deleting...");
                sharedPrefs.delete();
            }
        }
    }

    @Nullable
    public Context getContext() {
        return mContext;
    }

    private void setContext(Context context) {
        if (context != null) {
            mContext = context.getApplicationContext();
        }
    }

    public static void setWriteLocked(boolean isLocked) {
        synchronized (sWriteLock) {
            sIsWriteLocked = isLocked;
        }

        if (!isLocked) {
            List<File> files;

            synchronized (sWaiting) {
                files = new ArrayList<>(sWaiting.keySet());
            }

            for (File file : files) {
                sWriter.execute(() -> write(file));
            }
        }
    }

    public static boolean awaitWrites() {
        return awaitWrites(WRITE_TIMEOUT_MS);
    }

    public static boolean awaitWrites(long timeoutMs) {
        List<File> files;

        synchronized (sWaiting) {
            files = new ArrayList<>(sWaiting.keySet());
        }

        try {
            return sWriter.submit(() -> {
                boolean isWritten = true;

                for (File file : files) {
                    isWritten &= write(file);
                }

                return isWritten;
            }).get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            Log.e(TAG, "Can't wait for the data: %s", e.getMessage());
        }

        return false;
    }

    private static boolean write(File destination) {
        synchronized (sWriteLock) {
            if (sIsWriteLocked) {
                return false;
            }

            String data;

            synchronized (sWaiting) {
                data = sWaiting.get(destination);
            }

            if (data == null) {
                return true;
            }

            if (!FileHelpers.stringToFile(data, destination)) {
                return false;
            }

            synchronized (sWaiting) {
                if (sWaiting.get(destination) == data) {
                    sWaiting.remove(destination);
                }
            }

            return true;
        }
    }

    public void putLong(String key, long val) {
        if (sIsWriteLocked) {
            return;
        }

        mPrefs.edit()
                .putLong(key, val)
                .apply();
    }

    public long getLong(String key, long defVal) {
        return mPrefs.getLong(key, defVal);
    }

    public void putInt(String key, int val) {
        if (sIsWriteLocked) {
            return;
        }

        mPrefs.edit()
                .putInt(key, val)
                .apply();
    }

    public int getInt(String key, int defVal) {
        return mPrefs.getInt(key, defVal);
    }

    public void putBoolean(String key, boolean val) {
        if (sIsWriteLocked) {
            return;
        }

        mPrefs.edit()
                .putBoolean(key, val)
                .apply();
    }

    public boolean getBoolean(String key, boolean defVal) {
        return mPrefs.getBoolean(key, defVal);
    }

    public void putString(String key, String  val) {
        if (sIsWriteLocked) {
            return;
        }

        mPrefs.edit()
                .putString(key, val)
                .apply();
    }

    public String getString(String key, String defVal) {
        return mPrefs.getString(key, defVal);
    }

    public void clear() {
        mPrefs.edit()
                .clear()
                .apply();
    }

    @Nullable
    protected String getPrefsDir() {
        return null;
    }

    final public String getData(String key) {
        File source = getStorageFile(key);
        String data;

        synchronized (sWaiting) {
            data = sWaiting.get(source);
        }

        if (data == null) {
            data = FileHelpers.getFileContents(source);
        }

        if (data == null) {
            data = getString(key, null);
            putString(key, null);
            setData(key, data);
        }

        return data;
    }

    final public void setData(String key, String data) {
        if (checkData(key, data)) {
            File destination = getStorageFile(key);

            if (data == null || destination == null) {
                return;
            }

            synchronized (sWaiting) {
                sWaiting.put(destination, data);
            }

            sWriter.execute(() -> write(destination));
        }
    }

    private File getStorageFile(String key) {
        String prefsDir = getPrefsDir();

        if (prefsDir == null) {
            throw new IllegalStateException(TAG + ": getPrefsDir() cannot be null. Probably, you forgot to override it.");
        }

        if (key == null) {
            return null;
        }

        return new File(FileHelpers.getFilesDir(getContext()), prefsDir + "/" + key);
    }

    private boolean checkData(String key, String data) {
        if (mDataHashes == null) {
            mDataHashes = new HashMap<>();
        }

        Integer oldHashCode = mDataHashes.get(key);
        int newHashCode = data != null ? data.hashCode() : -1;

        if (oldHashCode != null && oldHashCode == newHashCode) {
            return false;
        }

        mDataHashes.put(key, newHashCode);

        return true;
    }
}
