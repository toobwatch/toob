package watch.toob.tv.ui.playback.mod.surface;

import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import androidx.leanback.app.PlaybackSupportFragment;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout.ResizeMode;
import com.google.android.exoplayer2.ui.SubtitleView;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.app.models.playback.manager.PlayerEngine;
import watch.toob.common.prefs.PlayerData;
import watch.toob.common.misc.DeviceKind;
import watch.toob.common.prefs.PlayerTweaksData;
import watch.toob.tv.util.ViewUtil;

public class SurfacePlaybackFragment extends PlaybackSupportFragment {
    private SurfaceWrapper mVideoSurfaceWrapper;
    private AspectRatioFrameLayout mVideoSurfaceRoot;
    private SubtitleView mLeanbackSubtitles;
    private int mSubtitlesPadding;
    private int mBackgroundResId;
    private float mAspectRatio;
    private float mPixelRatio = 1.0f;
    private float mVideoAspectRatio;
    private boolean mBoundsAnimPending;
    private static final long BOUNDS_ANIM_MS = 480;
    private boolean mVideoFitted;
    private float mFitFreeWidth;
    private int mFitToken;

    @Override
    public View onCreateView(
            LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        ViewGroup root = (ViewGroup) super.onCreateView(inflater, container, savedInstanceState);
        if (root == null) {
            throw new IllegalStateException("Can't create root of SurfacePlaybackFragment");
        }
        mVideoSurfaceWrapper = (PlayerTweaksData.instance(getContext()).isTextureViewEnabled() || DeviceKind.isTouch(getContext()) ||
                PlayerData.instance(getContext()).getRotationAngle() != 0) ?
                new TextureViewWrapper(getContext(), root) : new SurfaceViewWrapper(getContext(), root);
        mVideoSurfaceRoot = root.findViewById(watch.toob.tv.R.id.surface_root);
        mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
        mVideoSurfaceRoot.setAspectRatioListener((targetAspectRatio, naturalAspectRatio, aspectRatioMismatch) -> scaleIfNeeded());
        mVideoSurfaceRoot.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (mVideoFitted && (r - l != or - ol || b - t != ob - ot || l != ol || t != ot)) {
                v.post(() -> applyFit(true, false));
            }
            if (r - l != or - ol || b - t != ob - ot) {
                v.post(this::scaleIfNeeded);
            }
        });
        mLeanbackSubtitles = root.findViewById(watch.toob.tv.R.id.leanback_subtitles);
        mSubtitlesPadding = mLeanbackSubtitles.getPaddingLeft();
        setBackgroundType(PlaybackSupportFragment.BG_LIGHT);
        return root;
    }

    public void setSurfaceHolderCallback(SurfaceHolder.Callback callback) {
        if (mVideoSurfaceWrapper != null) {
            mVideoSurfaceWrapper.setSurfaceHolderCallback(callback);
        }
    }

    @Override
    protected void onVideoSizeChanged(int width, int height) {
        mVideoAspectRatio = ((float) width) / height;
        onVideoAspect(mVideoAspectRatio);
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());
    }

    protected void renewVideoSurface() {
        if (!(mVideoSurfaceWrapper instanceof TextureViewWrapper) || mVideoSurfaceRoot == null) {
            return;
        }

        View surfaceView = mVideoSurfaceWrapper.getSurfaceView();
        mVideoSurfaceRoot.removeView(surfaceView);
        mVideoSurfaceRoot.addView(surfaceView, 0);
    }

    protected void onVideoAspect(float ratio) {
    }

    public View getSurfaceView() {
        return mVideoSurfaceWrapper.getSurfaceView();
    }

    @Override
    public void onDestroyView() {
        mVideoSurfaceWrapper = null;
        super.onDestroyView();
    }

    protected @ResizeMode int getResize() {
        return mVideoSurfaceRoot.getResizeMode();
    }

    protected void setResize(@ResizeMode int resizeMode) {
        mVideoSurfaceRoot.setResizeMode(resizeMode);
    }

    protected void setZoom(int percents) {
        if (mVideoSurfaceRoot.getZoom() != percents) {
            prepareBoundsAnimation();
        }
        mVideoSurfaceRoot.setZoom(percents);
    }

    public void fitVideoBeside(int freeWidthPx) {
        if (mVideoSurfaceRoot == null || !canTransformVideo()) {
            return;
        }
        mVideoFitted = true;
        mFitFreeWidth = freeWidthPx;
        final int token = ++mFitToken;
        Looper.myQueue().addIdleHandler(() -> {
            if (token == mFitToken && mVideoFitted) {
                applyFit(true, true);
            }
            return false;
        });
    }

    public void unfitVideo() {
        if (!mVideoFitted) {
            return;
        }
        mVideoFitted = false;
        mFitToken++;
        applyFit(false, true);
    }

    protected boolean canTransformVideo() {
        return Build.VERSION.SDK_INT >= 29 || mVideoSurfaceWrapper instanceof TextureViewWrapper;
    }

    private void applyFit(boolean fit, boolean animate) {
        View v = mVideoSurfaceRoot;
        View parent = v != null ? (View) v.getParent() : null;
        if (v == null || parent == null || v.getWidth() == 0 || v.getHeight() == 0 || v.getRotation() != 0 || v.getScaleX() < 0) {
            return;
        }
        float s = 1f;
        float tx = 0f;
        float ty = 0f;
        if (fit) {
            float free = Math.min(mFitFreeWidth, parent.getWidth());
            s = Math.min(1f, Math.min(free / v.getWidth(), (float) parent.getHeight() / v.getHeight()));
            tx = free / 2f - v.getWidth() * s / 2f - v.getLeft();
            ty = parent.getHeight() / 2f - v.getHeight() * s / 2f - v.getTop();
        }
        moveTo(v, s, tx, ty, animate);
        if (mLeanbackSubtitles != null && mLeanbackSubtitles.getParent() == parent) {
            float a = v.getLeft() + tx - s * v.getLeft();
            float b = v.getTop() + ty - s * v.getTop();
            View sub = mLeanbackSubtitles;
            moveTo(sub, s, fit ? a - sub.getLeft() * (1 - s) : 0f, fit ? b - sub.getTop() * (1 - s) : 0f, animate);
        }
    }

    private static void moveTo(View view, float s, float tx, float ty, boolean animate) {
        view.animate().cancel();
        view.setPivotX(0);
        view.setPivotY(0);
        if (!animate) {
            view.setScaleX(s);
            view.setScaleY(s);
            view.setTranslationX(tx);
            view.setTranslationY(ty);
            return;
        }
        view.animate()
                .scaleX(s).scaleY(s).translationX(tx).translationY(ty)
                .setDuration(BOUNDS_ANIM_MS)
                .setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f))
                .start();
    }

    private void prepareBoundsAnimation() {
        final View v = mVideoSurfaceRoot;
        if (mVideoFitted) {
            return;
        }
        if (v == null || mBoundsAnimPending || v.getWidth() == 0 || v.getHeight() == 0 || !v.isAttachedToWindow()) {
            return;
        }
        if (Build.VERSION.SDK_INT < 29 && !(mVideoSurfaceWrapper instanceof TextureViewWrapper)) {
            return;
        }
        if (v.getScaleX() < 0 || v.getRotation() != 0) {
            return;
        }
        v.animate().cancel();
        v.setPivotX(0);
        v.setPivotY(0);
        final float fromLeft = v.getLeft() + v.getTranslationX();
        final float fromTop = v.getTop() + v.getTranslationY();
        final float fromWidth = v.getWidth() * v.getScaleX();
        final float fromHeight = v.getHeight() * v.getScaleY();
        mBoundsAnimPending = true;
        v.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                if (v.isLayoutRequested()) {
                    return true;
                }
                v.getViewTreeObserver().removeOnPreDrawListener(this);
                mBoundsAnimPending = false;
                int w = v.getWidth();
                int h = v.getHeight();
                if (w == 0 || h == 0) {
                    return true;
                }
                float sx = fromWidth / w;
                float sy = fromHeight / h;
                float tx = fromLeft - v.getLeft();
                float ty = fromTop - v.getTop();
                if (Math.abs(sx - 1) < 0.005f && Math.abs(sy - 1) < 0.005f && Math.abs(tx) < 1 && Math.abs(ty) < 1) {
                    v.setScaleX(1);
                    v.setScaleY(1);
                    v.setTranslationX(0);
                    v.setTranslationY(0);
                    return true;
                }
                v.setScaleX(sx);
                v.setScaleY(sy);
                v.setTranslationX(tx);
                v.setTranslationY(ty);
                v.animate()
                        .scaleX(1).scaleY(1).translationX(0).translationY(0)
                        .setDuration(BOUNDS_ANIM_MS)
                        .setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f))
                        .start();
                return true;
            }
        });
    }

    protected void setAspect(float aspectRatio) {
        mAspectRatio = aspectRatio;
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());
    }

    protected void setRotation(int angle) {
        if (Helpers.floatEquals(mVideoSurfaceRoot.getRotation(), angle) || mVideoSurfaceWrapper == null) {
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper) {
            mVideoSurfaceRoot.setRotation(angle);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setRotation(angle);

            ((PlayerEngine) this).restartEngine();
        }
    }

    protected void setFlipEnabled(boolean enabled) {
        float scaleX = enabled ? -1f : 1f;

        if (Helpers.floatEquals(mVideoSurfaceRoot.getScaleX(), scaleX) || mVideoSurfaceWrapper == null) {
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper) {
            mVideoSurfaceRoot.setScaleX(scaleX);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setScaleX(scaleX);

            ((PlayerEngine) this).restartEngine();
        }
    }

    private void scaleIfNeeded() {
        if (!(mVideoSurfaceWrapper instanceof TextureViewWrapper)) {
            return;
        }

        if (mVideoSurfaceRoot.getWidth() == 0 || mVideoSurfaceRoot.getHeight() == 0) {
            return;
        }

        float angle = mVideoSurfaceRoot.getRotation();

        int width, height;

        if (Helpers.floatEquals(angle, 90) || Helpers.floatEquals(angle, 270)) {
            float ratio = mVideoSurfaceRoot.getWidth() / ((float) mVideoSurfaceRoot.getHeight());

            width = mVideoSurfaceRoot.getHeight();
            height = (int) (mVideoSurfaceRoot.getHeight() / ratio);
        } else {
            width = ViewGroup.LayoutParams.MATCH_PARENT;
            height = ViewGroup.LayoutParams.MATCH_PARENT;
        }

        View textureView = mVideoSurfaceWrapper.getSurfaceView();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) textureView.getLayoutParams();
        if (params.width == width && params.height == height && params.gravity == Gravity.CENTER) {
            return;
        }
        params.width = width;
        params.height = height;
        params.gravity = Gravity.CENTER;
        textureView.setLayoutParams(params);
    }

    protected void setPixelRatio(float pixelRatio) {
        mPixelRatio = pixelRatio;
    }

    protected void setBackgroundResource(int resId) {
        if (resId <= 0 || mBackgroundResId == resId) {
            return;
        }

        View backgroundView = (View) Helpers.getField(this, "mBackgroundView");

        if (backgroundView != null) {
            backgroundView.setBackgroundResource(resId);
            mBackgroundResId = resId;
        }
    }

    protected void setGravity(int gravity) {
        ViewGroup.LayoutParams lp = mVideoSurfaceRoot.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams && ((FrameLayout.LayoutParams) lp).gravity != gravity) {
            prepareBoundsAnimation();
        }
        ViewUtil.setGravity(mVideoSurfaceRoot, gravity);

        scaleSubtitles(gravity);
    }

    private void scaleSubtitles(int gravity) {
        if ((gravity & Gravity.START) == Gravity.START) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.START);
        } else if ((gravity & Gravity.END) == Gravity.END) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.END);
        } else if ((gravity & Gravity.CENTER) == Gravity.CENTER) {
            scaleSubtitles(ViewGroup.LayoutParams.MATCH_PARENT, mSubtitlesPadding, Gravity.CENTER);
        }
    }

    private void scaleSubtitles(int width, int padding, int gravity) {
        ViewUtil.setWidth(mLeanbackSubtitles, width);
        ViewUtil.setPadding(mLeanbackSubtitles, padding);
        ViewUtil.setGravity(mLeanbackSubtitles, gravity);
    }

    private int scaleSubsWidth() {
        View parent = (View) mLeanbackSubtitles.getParent();
        return parent.getWidth() / 100 * calculateZoom();
    }

    private int scaleSubsPadding() {
        return mSubtitlesPadding / 100 * calculateZoom();
    }

    private int calculateZoom() {
        View parent = (View) mLeanbackSubtitles.getParent();
        int widthRatio = mVideoSurfaceRoot.getWidth() * 100 / parent.getWidth();
        return mVideoSurfaceRoot.getZoom() * widthRatio / 100;
    }

    private float calculateAspectRatio() {
        return (mAspectRatio == 0 ? mVideoAspectRatio : mAspectRatio) * mPixelRatio;
    }
}
