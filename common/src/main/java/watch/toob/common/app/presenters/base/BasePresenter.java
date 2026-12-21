package watch.toob.common.app.presenters.base;

import android.app.Activity;
import android.content.Context;
import android.view.View;

import androidx.fragment.app.Fragment;

import watch.toob.mediaserviceinterfaces.CommentsService;
import watch.toob.mediaserviceinterfaces.ContentService;
import watch.toob.mediaserviceinterfaces.MediaItemService;
import watch.toob.mediaserviceinterfaces.NotificationsService;
import watch.toob.mediaserviceinterfaces.SignInService;
import watch.toob.common.app.models.data.Playlist;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.data.VideoGroup;
import watch.toob.common.app.presenters.BrowsePresenter;
import watch.toob.common.app.presenters.ChannelPresenter;
import watch.toob.common.app.presenters.ChannelUploadsPresenter;
import watch.toob.common.app.presenters.PlaybackPresenter;
import watch.toob.common.app.presenters.SearchPresenter;
import watch.toob.common.app.presenters.interfaces.Presenter;
import watch.toob.common.app.presenters.service.SidebarService;
import watch.toob.common.app.views.BrowseView;
import watch.toob.common.app.views.ChannelUploadsView;
import watch.toob.common.app.views.ChannelView;
import watch.toob.common.app.views.PlaybackView;
import watch.toob.common.app.views.SearchView;
import watch.toob.common.app.views.ViewManager;
import watch.toob.common.misc.MediaServiceManager;
import watch.toob.common.misc.MotherActivity;
import watch.toob.common.misc.ScreensaverManager;
import watch.toob.common.misc.TickleManager;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.prefs.MainUIData;
import watch.toob.common.prefs.PlayerTweaksData;
import watch.toob.common.prefs.SearchData;
import watch.toob.common.utils.Utils;
import watch.toob.youtubeapi.service.YouTubeServiceManager;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.List;

public abstract class BasePresenter<T> implements Presenter<T> {
    private WeakReference<T> mView = new WeakReference<>(null);
    private WeakReference<Activity> mActivity = new WeakReference<>(null);
    private WeakReference<Context> mApplicationContext = new WeakReference<>(null);

    public BasePresenter(Context context) {
        setContext(context);
    }

    @Override
    public void setView(T view) {
        if (checkView(view)) {
            mView = new WeakReference<>(view);
        }
    }

    @Override
    public T getView() {
        T view = mView.get();

        return checkView(view) ? view : null;
    }

    @Override
    public void setContext(Context context) {
        if (context == null) {
            return;
        }

        if (context instanceof Activity && Utils.checkActivity((Activity) context)) {
            mActivity = new WeakReference<>((Activity) context);
        }

        mApplicationContext = new WeakReference<>(context.getApplicationContext());
    }

    @Override
    public Context getContext() {
        Activity activity = null;

        Activity viewActivity = getViewActivity(mView.get());

        if (viewActivity != null) {
            activity = viewActivity;
        } else if (mActivity.get() != null) {
            activity = mActivity.get();
        }

        return Utils.checkActivity(activity) ? activity : mApplicationContext.get();
    }

    @Override
    public void onViewInitialized() {
        enableSync();
        enableScreenOffIfNeeded();
    }

    @Override
    public void onViewDestroyed() {
    }

    @Override
    public void onViewPaused() {
    }

    @Override
    public void onViewResumed() {
        if (canViewBeSynced()) {
            if (syncItem(Playlist.instance().getChangedItems())) {
                Playlist.instance().onNewSession();
            }
        }

        enableScreenOffIfNeeded();
    }

    @Override
    public void onFinish() {
        if (getSearchData().getTempBackgroundModeClass() == this.getClass() &&
            getPlaybackPresenter().isRunningInBackground()) {
            getViewManager().startView(PlaybackView.class);
        }
    }

    protected void removeItem(Video item) {
        removeItem(Collections.singletonList(item), VideoGroup.ACTION_REMOVE);
    }

    protected void removeItemAuthor(Video item) {
        removeItem(Collections.singletonList(item), VideoGroup.ACTION_REMOVE_AUTHOR);
    }

    private void removeItem(List<Video> items, int action) {
        if (items.isEmpty()) {
            return;
        }

        VideoGroup removedGroup = VideoGroup.from(items);
        removedGroup.setAction(action);
        T view = getView();

        updateView(removedGroup, view);
    }

    public boolean syncItem(Video item) {
        return syncItem(Collections.singletonList(item));
    }

    public boolean syncItem(List<Video> items) {
        if (items.isEmpty()) {
            return false;
        }

        VideoGroup syncGroup = VideoGroup.from(items);
        syncGroup.setAction(VideoGroup.ACTION_SYNC);
        T view = getView();

        return updateView(syncGroup, view);
    }

    private boolean canViewBeSynced() {
        T view = getView();
        return view instanceof BrowseView ||
               view instanceof ChannelView ||
               view instanceof ChannelUploadsView ||
               view instanceof SearchView;
    }

    private boolean updateView(VideoGroup group, T view) {
        if (view instanceof BrowseView) {
            ((BrowseView) view).updateSection(group);
        } else if (view instanceof ChannelView) {
            ((ChannelView) view).update(group);
        } else if (view instanceof ChannelUploadsView) {
            ((ChannelUploadsView) view).update(group);
        } else if (view instanceof SearchView) {
            ((SearchView) view).updateSearch(group);
        } else if (view instanceof PlaybackView) {
            ((PlaybackView) view).updateSuggestions(group);
        } else {
            return false;
        }

        return true;
    }

    private void enableSync() {
        if (this instanceof PlaybackPresenter) {
            Playlist.instance().onNewSession();
        }
    }

    private void enableScreenOffIfNeeded() {
        if (this instanceof BrowsePresenter
                || this instanceof SearchPresenter
                || this instanceof ChannelPresenter
                || this instanceof ChannelUploadsPresenter) {
            ScreensaverManager manager = getScreensaverManager();

            if (manager == null) {
                return;
            }

            if (getPlayerTweaksData().isBootScreenOffEnabled()
                    && getPlayerTweaksData().getScreenOffTimeoutSec() == 0
                    && getPlayerTweaksData().getScreenOffDimmingPercents() < 100) {
                manager.setBlocked(true);
                manager.doScreenOff();
            } else {
                manager.setBlocked(false);
                manager.enable();
            }
        }
    }

    private static <T> boolean checkView(T view) {
        Activity activity = getViewActivity(view);

        return Utils.checkActivity(activity);
    }

    @SuppressWarnings("deprecation")
    private static <T> Activity getViewActivity(T view) {
        Activity activity = null;

        if (view instanceof Fragment) {
            activity = ((Fragment) view).getActivity();
        } else if (view instanceof android.app.Fragment) {
            activity = ((android.app.Fragment) view).getActivity();
        } else if (view instanceof Activity) {
            activity = (Activity) view;
        } else if (view instanceof ActivityOwner) {
            activity = ((ActivityOwner) view).getOwnerActivity();
        } else if (view instanceof View) {
            Context context = ((View) view).getContext();
            if (context instanceof Activity) {
                activity = (Activity) context;
            }
        }
        return activity;
    }

    protected MainUIData getMainUIData() {
        return MainUIData.instance(getContext());
    }

    protected GeneralData getGeneralData() {
        return GeneralData.instance(getContext());
    }

    protected SearchData getSearchData() {
        return SearchData.instance(getContext());
    }

    protected SidebarService getSidebarService() {
        return SidebarService.instance(getContext());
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

    protected MediaServiceManager getServiceManager() {
        return MediaServiceManager.instance();
    }

    protected ViewManager getViewManager() {
        return ViewManager.instance(getContext());
    }

    protected TickleManager getTickleManager() {
        return TickleManager.instance();
    }

    protected PlaybackPresenter getPlaybackPresenter() {
        return PlaybackPresenter.instance(getContext());
    }

    protected PlayerTweaksData getPlayerTweaksData() {
        return PlayerTweaksData.instance(getContext());
    }

    protected ScreensaverManager getScreensaverManager() {
        Context context = getContext();
        if (context instanceof MotherActivity) {
            return ((MotherActivity) context).getScreensaverManager();
        }

        return null;
    }
}
