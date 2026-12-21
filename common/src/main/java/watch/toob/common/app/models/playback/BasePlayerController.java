package watch.toob.common.app.models.playback;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;

import androidx.annotation.Nullable;

import com.google.android.exoplayer2.Format;
import watch.toob.mediaserviceinterfaces.CommentsService;
import watch.toob.mediaserviceinterfaces.ContentService;
import watch.toob.mediaserviceinterfaces.MediaItemService;
import watch.toob.mediaserviceinterfaces.NotificationsService;
import watch.toob.mediaserviceinterfaces.SignInService;
import watch.toob.mediaserviceinterfaces.data.MediaItemMetadata;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.playback.listener.PlayerEventListener;
import watch.toob.common.app.models.playback.service.VideoStateService;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.PlaybackPresenter;
import watch.toob.common.app.presenters.SearchPresenter;
import watch.toob.common.app.views.PlaybackView;
import watch.toob.common.app.views.ViewManager;
import watch.toob.common.exoplayer.selector.FormatItem;
import watch.toob.common.misc.MediaServiceManager;
import watch.toob.common.misc.MotherActivity;
import watch.toob.common.misc.ScreensaverManager;
import watch.toob.common.prefs.SponsorBlockData;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.prefs.MainUIData;
import watch.toob.common.prefs.PlayerData;
import watch.toob.common.prefs.PlayerTweaksData;
import watch.toob.common.prefs.RemoteControlData;
import watch.toob.common.prefs.SearchData;
import watch.toob.youtubeapi.service.YouTubeServiceManager;
import watch.toob.youtubeapi.service.internal.MediaServiceData;

public abstract class BasePlayerController implements PlayerEventListener {
    public static boolean sVideoFitHandledByUi;
    private PlaybackPresenter mMainController;
    private Context mContext;
    private final Runnable mFitVideoStart = () -> {
        if (sVideoFitHandledByUi) {
            return;
        }
        AppDialogPresenter settingsPresenter = getAppDialogPresenter();
        if (getPlayer() == null || settingsPresenter.isOverlay() || getPlayerTweaksData().isDontResizeVideoToFitDialogEnabled()) {
            return;
        }
        FormatItem videoFormat = getPlayer().getVideoFormat();
        Format format = videoFormat != null && videoFormat.getTrack() != null ? videoFormat.getTrack().format : null;
        if (format == null) {
            return;
        }
        getPlayer().showControls(false);
        float dialogWidth = Helpers.isCutoutMode(getContext()) ? 33 : 37 * getMainUIData().getUIScale();
        float initialZoom = 100;
        float totalZoom = initialZoom - dialogWidth;
        float ratio = format.width / (float) format.height;
        float targetRatio = 16/9f;
        float multiplier = targetRatio / ratio;
        if (multiplier > 1) {
            totalZoom *= multiplier;
        }
        if (totalZoom > 130) {
            return;
        }
        getPlayer().setZoomPercents(Math.round(totalZoom));
        getPlayer().setVideoGravity(settingsPresenter.isComments() && getPlayerTweaksData().isCommentsPlacedLeft() ?
                Gravity.END | Gravity.CENTER_VERTICAL : Gravity.START | Gravity.CENTER_VERTICAL);
    };
    private final Runnable mFitVideoFinish = () -> {
        if (sVideoFitHandledByUi) {
            return;
        }
        if (getPlayer() == null || getPlayerTweaksData().isDontResizeVideoToFitDialogEnabled()) {
            return;
        }
        getPlayer().setZoomPercents(getPlayerData().getZoomPercents());
        getPlayer().setVideoGravity(Gravity.CENTER);
    };

    public void setMainController(PlaybackPresenter mainController) {
        mMainController = mainController;
    }

    protected PlayerEventListener getMainController() {
        return mMainController;
    }

    protected <T extends PlayerEventListener> T getController(Class<T> clazz) {
        return mMainController != null ? mMainController.getController(clazz) : null;
    }

    @Nullable
    public PlaybackView getPlayer() {
        return mMainController != null ? mMainController.getPlayer() : null;
    }

    @Nullable
    public Video getVideo() {
        return mMainController != null ? mMainController.getVideo() : null;
    }

    protected void setAltContext(Context context) {
        mContext = context;
    }

    public Context getContext() {
        return mMainController != null ? mMainController.getContext() : mContext;
    }

    public Activity getActivity() {
        return mMainController != null ? mMainController.getActivity() : null;
    }
    
    @Override
    public void onInit() {
    }

    @Override
    public void onNewVideo(Video item) {
    }

    @Override
    public void onSuggestionItemClicked(Video item) {
    }

    @Override
    public void onSuggestionItemLongClicked(Video item) {
    }

    @Override
    public void onScrollEnd(Video item) {
    }

    @Override
    public boolean onPreviousClicked() {
        return false;
    }

    @Override
    public boolean onNextClicked() {
        return false;
    }

    @Override
    public void onViewCreated() {
    }

    @Override
    public void onViewDestroyed() {
    }

    @Override
    public void onViewPaused() {
    }

    @Override
    public void onViewResumed() {
    }

    @Override
    public void onFinish() {
    }

    @Override
    public void onSourceChanged(Video item) {
    }

    @Override
    public void onVideoLoaded(Video item) {
    }

    @Override
    public void onEngineInitialized() {
    }

    @Override
    public void onEngineReleased() {
    }

    @Override
    public void onEngineError(int type, int rendererIndex, Throwable error) {
    }

    @Override
    public void onPlay() {
    }

    @Override
    public void onPause() {
    }

    @Override
    public void onPlayClicked() {
    }

    @Override
    public void onPauseClicked() {
    }

    @Override
    public void onSeekEnd() {
    }

    @Override
    public void onSeekPositionChanged(long positionMs) {
    }

    @Override
    public void onSpeedChanged(float speed) {
    }

    @Override
    public void onPlayEnd() {
    }

    @Override
    public void onBuffering() {
    }

    @Override
    public void onControlsShown(boolean shown) {
    }

    @Override
    public boolean onKeyDown(int keyCode) {
        return false;
    }

    @Override
    public void onTrackSelected(FormatItem track) {
    }

    @Override
    public void onTrackChanged(FormatItem track) {
    }

    @Override
    public void onButtonClicked(int buttonId, int buttonState) {
    }

    @Override
    public void onButtonLongClicked(int buttonId, int buttonState) {
    }

    @Override
    public void onTickle() {
    }

    @Override
    public void onMetadata(MediaItemMetadata metadata) {
    }

    protected PlayerData getPlayerData() {
        return PlayerData.instance(getContext());
    }

    protected GeneralData getGeneralData() {
        return GeneralData.instance(getContext());
    }

    protected MediaServiceData getMediaServiceData() {
        return MediaServiceData.instance();
    }

    protected PlayerTweaksData getPlayerTweaksData() {
        return PlayerTweaksData.instance(getContext());
    }

    protected RemoteControlData getRemoteControlData() {
        return RemoteControlData.instance(getContext());
    }

    protected VideoStateService getStateService() {
        return VideoStateService.instance(getContext());
    }

    protected SponsorBlockData getSponsorBlockData() {
        return SponsorBlockData.instance(getContext());
    }

    protected SearchData getSearchData() {
        return SearchData.instance(getContext());
    }

    protected MainUIData getMainUIData() {
        return MainUIData.instance(getContext());
    }

    protected MediaServiceManager getServiceManager() {
        return MediaServiceManager.instance();
    }

    protected ViewManager getViewManager() {
        return ViewManager.instance(getContext());
    }

    protected AppDialogPresenter getAppDialogPresenter() {
        return AppDialogPresenter.instance(getContext());
    }

    protected CommentsService getCommentsService() {
        return YouTubeServiceManager.instance().getCommentsService();
    }

    protected ContentService getContentService() {
        return YouTubeServiceManager.instance().getContentService();
    }

    protected SignInService getSignInService() {
        return YouTubeServiceManager.instance().getSignInService();
    }

    protected NotificationsService getNotificationsService() {
        return YouTubeServiceManager.instance().getNotificationsService();
    }

    protected MediaItemService getMediaItemService() {
        return YouTubeServiceManager.instance().getMediaItemService();
    }

    protected SearchPresenter getSearchPresenter() {
        return SearchPresenter.instance(getContext());
    }

    protected PlaybackPresenter getPlaybackPresenter() {
        return PlaybackPresenter.instance(getContext());
    }

    protected boolean isEmbedPlayer() {
        return getPlayer() != null && getPlayer().isEmbed();
    }

    protected boolean isEmbedMuted() {
        return getPlayer() != null && getPlayer().isEmbedMuted();
    }

    protected ScreensaverManager getScreensaverManager() {
        Activity activity = getActivity();
        if (activity instanceof MotherActivity) {
            return ((MotherActivity) activity).getScreensaverManager();
        }

        return null;
    }

    protected void fitVideoIntoDialog() {
        if (getPlayer() == null) {
            return;
        }

        AppDialogPresenter settingsPresenter = getAppDialogPresenter();

        settingsPresenter.setOnStart(mFitVideoStart);

        settingsPresenter.setOnFinish(mFitVideoFinish);
    }
}
