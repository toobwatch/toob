package watch.toob.common.misc;

import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.utils.Utils;
import watch.toob.sharedutils.misc.WeakHashSet;

public class TickleManager {
    private static final String TAG = TickleManager.class.getSimpleName();
    private static TickleManager sInstance;
    private final Runnable mUpdateHandler = this::updateTickle;
    private final WeakHashSet<TickleListener> mListeners = new WeakHashSet<>();
    private boolean mIsEnabled = true;

    public interface TickleListener {
        void onTickle();
    }

    private TickleManager() {
    }

    public static TickleManager instance() {
        if (sInstance == null) {
            sInstance = new TickleManager();
        }

        return sInstance;
    }

    public void addListener(TickleListener listener) {
        if (mListeners.add(listener)) {
            if (mListeners.size() == 1) {
                updateTickle();
            } else if (isEnabled()) {
                listener.onTickle();
            }
        }
    }

    public void removeListener(TickleListener listener) {
        mListeners.remove(listener);
    }

    public void setEnabled(boolean enabled) {
        mIsEnabled = enabled;
        updateTickle();
    }

    public boolean isEnabled() {
        return mIsEnabled;
    }

    public void clear() {
        mListeners.clear();
        updateTickle();
    }

    public void runTask(Runnable task, long delayMs) {
        Utils.removeCallbacks(task);
        Utils.postDelayed(task, delayMs);
    }

    private void updateTickle() {
        Utils.removeCallbacks(mUpdateHandler);

        if (isEnabled() && !mListeners.isEmpty()) {
            mListeners.forEach(TickleListener::onTickle);

            long timeMillis = System.currentTimeMillis();
            long delayMs = 60_000 - timeMillis % 60_000;
            Log.d(TAG, "Updating tickle in %s ms...", delayMs);
            Utils.postDelayed(mUpdateHandler, delayMs);
        }
    }
}
