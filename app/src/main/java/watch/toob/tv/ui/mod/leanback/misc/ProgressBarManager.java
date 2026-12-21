package watch.toob.tv.ui.mod.leanback.misc;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

import androidx.core.content.ContextCompat;
import androidx.leanback.app.BrowseFragment;
import androidx.leanback.app.VerticalGridFragment;

import watch.toob.common.utils.Utils;
import watch.toob.tv.R;

public final class ProgressBarManager {
    private static final long SHOW_DELAY_MS = 500;
    private static final long HIDE_DELAY_MS = 50;
    private long mHideTimeMs;
    
    ViewGroup rootView;
    View mProgressBarView;
    boolean mEnableProgressBar = true;
    boolean mUserProvidedProgressBar;
    boolean mIsShowing;
    private int mPosition = Gravity.CENTER;

    private final Runnable showRunnable = new Runnable() {
        @Override
        public void run() {
            if (!mEnableProgressBar || (!mUserProvidedProgressBar && rootView == null)) {
                return;
            }

            if (mIsShowing) {
                if (mProgressBarView == null) {
                    mProgressBarView = createProgressBar(rootView, mPosition);
                } else if (mUserProvidedProgressBar) {
                    mProgressBarView.setVisibility(View.VISIBLE);
                }
            }
        }
    };

    private final Runnable hideRunnable = new Runnable() {
        @Override
        public void run() {
            if (mUserProvidedProgressBar) {
                mProgressBarView.setVisibility(View.INVISIBLE);
            } else if (mProgressBarView != null) {
                rootView.removeView(mProgressBarView);
                mProgressBarView = null;
            }
        }
    };

    private static View createProgressBar(ViewGroup rootView, int position) {
        ProgressBar progressBarView = new ProgressBar(
                rootView.getContext(), null, android.R.attr.progressBarStyleLarge);
        progressBarView.setIndeterminate(true);
        progressBarView.setIndeterminateDrawable(
                ContextCompat.getDrawable(rootView.getContext(), R.drawable.progress_large_holo));

        FrameLayout.LayoutParams progressBarParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        progressBarParams.gravity = position;
        rootView.addView(progressBarView, progressBarParams);

        return progressBarView;
    }

    public void setRootView(ViewGroup rootView) {
        this.rootView = rootView;
    }

    public void show() {
        if (mEnableProgressBar) {
            mIsShowing = true;
            Utils.removeCallbacks(hideRunnable);
            Utils.postDelayed(showRunnable, System.currentTimeMillis() - mHideTimeMs > HIDE_DELAY_MS ? SHOW_DELAY_MS : 0);
        }
    }

    public void hide() {
        mHideTimeMs = System.currentTimeMillis();
        mIsShowing = false;
        Utils.removeCallbacks(showRunnable);
        Utils.postDelayed(hideRunnable, HIDE_DELAY_MS);
    }

    public boolean isShowing() {
        return mIsShowing;
    }

    public void setProgressBarView(View progressBarView) {
        if (progressBarView.getParent() == null) {
            throw new IllegalArgumentException("Must have a parent");
        }

        this.mProgressBarView = progressBarView;
        this.mProgressBarView.setVisibility(View.INVISIBLE);
        mUserProvidedProgressBar = true;
    }

    public void disableProgressBar() {
        mEnableProgressBar = false;
    }

    public void enableProgressBar() {
        mEnableProgressBar = true;
    }

    public void setPosition(int position) {
        mPosition = position;
    }

    public static void setup(androidx.leanback.app.ProgressBarManager manager, ViewGroup rootView) {
        if (rootView != null) {
            manager.setProgressBarView(createProgressBar(rootView, Gravity.CENTER));
        }
    }
}
