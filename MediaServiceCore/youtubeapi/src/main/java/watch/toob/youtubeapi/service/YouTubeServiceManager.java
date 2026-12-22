package watch.toob.youtubeapi.service;

import androidx.annotation.NonNull;

import watch.toob.mediaserviceinterfaces.ChannelGroupService;
import watch.toob.mediaserviceinterfaces.CommentsService;
import watch.toob.mediaserviceinterfaces.ContentService;
import watch.toob.mediaserviceinterfaces.LiveChatService;
import watch.toob.mediaserviceinterfaces.MediaItemService;
import watch.toob.mediaserviceinterfaces.NotificationsService;
import watch.toob.mediaserviceinterfaces.RemoteControlService;
import watch.toob.mediaserviceinterfaces.ServiceManager;
import watch.toob.mediaserviceinterfaces.SignInService;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.mediaserviceinterfaces.data.MediaItemFormatInfo;
import watch.toob.youtubeapi.app.AppService;
import watch.toob.youtubeapi.app.PoTokenGate;
import watch.toob.youtubeapi.app.ReloadPlaybackGate;
import watch.toob.youtubeapi.channelgroups.ChannelGroupServiceImpl;
import watch.toob.googlecommon.common.locale.LocaleManager;
import watch.toob.youtubeapi.service.internal.FormatInfoWrapper;
import watch.toob.youtubeapi.service.internal.MediaServiceData;

import io.reactivex.disposables.Disposable;

public class YouTubeServiceManager implements ServiceManager {
    private static final String TAG = YouTubeServiceManager.class.getSimpleName();
    private static YouTubeServiceManager sInstance;
    private Disposable mRefreshCoreDataAction;

    private YouTubeServiceManager() {
        Log.d(TAG, "Starting...");
    }

    public static ServiceManager instance() {
        if (sInstance == null) {
            sInstance = new YouTubeServiceManager();
        }

        return sInstance;
    }

    @Override
    public SignInService getSignInService() {
        return getYouTubeSignInService();
    }

    @Override
    public RemoteControlService getRemoteControlService() {
        return getYouTubeRemoteControlService();
    }

    @Override
    public LiveChatService getLiveChatService() {
        return getYouTubeLiveChatService();
    }

    @Override
    public CommentsService getCommentsService() {
        return getYouTubeCommentsService();
    }

    @Override
    public ContentService getContentService() {
        return getYouTubeContentService();
    }

    @Override
    public MediaItemService getMediaItemService() {
        return getYouTubeMediaItemService();
    }

    @Override
    public NotificationsService getNotificationsService() {
        return getYouTubeNotificationsService();
    }

    @Override
    public ChannelGroupService getChannelGroupService() {
        return getChannelGroupServiceImpl();
    }

    @Override
    public void invalidateCache() {
        LocaleManager.unhold();
        getYouTubeSignInService().invalidateCache();
        getAppService().invalidateCache();
        FormatInfoWrapper.invalidateCache();
        FormatInfoWrapper.resetClient();
    }

    @Override
    public void invalidateFormatCache() {
        FormatInfoWrapper.invalidateCache();
    }

    @Override
    public void warmUpCacheIfNeeded() {
        if (RxHelper.isAnyActionRunning(mRefreshCoreDataAction)) {
            return;
        }

        mRefreshCoreDataAction =
                RxHelper.execute(RxHelper.fromRunnable(() -> {
                    getAppService().warmUpCacheIfNeeded(FormatInfoWrapper.getActualClient());
                    PoTokenGate.getPoToken(FormatInfoWrapper.getActualClient());
                }));
    }

    @Override
    public void switchNextClient() {
        FormatInfoWrapper.invalidateCache();
        FormatInfoWrapper.switchNextClient(false);
    }

    @Override
    public void switchNextClientNow() {
        FormatInfoWrapper.invalidateCache();
        FormatInfoWrapper.switchNextClient(true);
    }

    @Override
    public void switchNextSubsFormat() {
        FormatInfoWrapper.invalidateCache();
        FormatInfoWrapper.switchNextSubtitle();
    }

    @Override
    public void reloadPlayerResponse(String videoId, String reloadPlaybackToken) {
        FormatInfoWrapper.invalidateCache();
        ReloadPlaybackGate.setToken(videoId, reloadPlaybackToken);
    }

    @Override
    public void allowRestrictedVideos(boolean allow) {
        FormatInfoWrapper.allowRestrictedVideos(allow);
    }

    @Override
    public MediaItemFormatInfo prefetchFormatInfo(String videoId) {
        return FormatInfoWrapper.prefetch(videoId);
    }

    @NonNull
    private static YouTubeSignInService getYouTubeSignInService() {
        return YouTubeSignInService.instance();
    }

    @NonNull
    private static YouTubeRemoteControlService getYouTubeRemoteControlService() {
        return YouTubeRemoteControlService.instance();
    }

    @NonNull
    private static ContentService getYouTubeContentService() {
        return YouTubeContentService.instance();
    }

    @NonNull
    private static YouTubeMediaItemService getYouTubeMediaItemService() {
        return YouTubeMediaItemService.instance();
    }

    @NonNull
    private static YouTubeLiveChatService getYouTubeLiveChatService() {
        return YouTubeLiveChatService.instance();
    }

    @NonNull
    private static CommentsService getYouTubeCommentsService() {
        return YouTubeCommentsService.INSTANCE;
    }

    @NonNull
    private static AppService getAppService() {
        return AppService.instance();
    }

    @NonNull
    private static NotificationsService getYouTubeNotificationsService() {
        return YouTubeNotificationsService.INSTANCE;
    }

    @NonNull
    private static ChannelGroupService getChannelGroupServiceImpl() {
        return ChannelGroupServiceImpl.INSTANCE;
    }

    @NonNull
    private static MediaServiceData getMediaServiceData() {
        return MediaServiceData.instance();
    }
}
