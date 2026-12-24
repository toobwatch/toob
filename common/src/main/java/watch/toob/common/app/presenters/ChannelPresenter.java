package watch.toob.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;
import watch.toob.mediaserviceinterfaces.data.MediaGroup;
import watch.toob.mediaserviceinterfaces.data.MediaItem;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.R;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.data.VideoGroup;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.app.presenters.dialogs.VideoActionPresenter;
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import watch.toob.common.app.presenters.interfaces.VideoGroupPresenter;
import watch.toob.common.app.views.ChannelView;
import watch.toob.common.misc.BrowseProcessorManager;
import watch.toob.common.misc.ChildMode;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.common.utils.LoadingManager;
import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

import java.util.ArrayList;
import java.util.List;

public class ChannelPresenter extends BasePresenter<ChannelView> implements VideoGroupPresenter {
    private static final String TAG = ChannelPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static ChannelPresenter sInstance;
    private final BrowseProcessorManager mBrowseProcessor;
    private String mChannelId;
    private final List<List<MediaGroup>> mPendingGroups = new ArrayList<>();
    private Disposable mUpdateAction;
    private Disposable mScrollAction;
    private int mSortIdx;
    private Video mChannel;
    private boolean mLoadFailed;

    private interface OnChannelId {
        void onChannelId(String channelId);
    }

    public interface OnUploadsRow {
        void onUploadsRow(Observable<MediaGroup> row);
    }

    public ChannelPresenter(Context context) {
        super(context);
        mBrowseProcessor = new BrowseProcessorManager(getContext(), this::syncItem);
    }

    public static ChannelPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new ChannelPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();

        if (mChannelId != null) {
            getView().clear();
            updateRows(obtainChannelObservable(mChannelId));
        } else if (!mPendingGroups.isEmpty()) {
            getView().clear();
            for (List<MediaGroup> group : mPendingGroups) {
                updateRows(group);
            }
            mPendingGroups.clear();
        }
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        disposeActions();
    }

    @Override
    public void onFinish() {
        super.onFinish();

        mChannelId = null;
        mChannel = null;
        mPendingGroups.clear();
        disposeActions();
    }

    @Override
    public void onVideoItemSelected(Video item) {
    }

    @Override
    public void onVideoItemClicked(Video item) {
        VideoActionPresenter.instance(getContext()).apply(item);
    }

    @Override
    public void onVideoItemLongClicked(Video item) {
        VideoMenuPresenter.instance(getContext()).showMenu(item);
    }

    @Override
    public void onScrollEnd(Video item) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.");
            return;
        }

        if (item.getGroup() == null) {
            Log.e(TAG, "Can't scroll. Video group is null.");
            return;
        }

        VideoGroup group = item.getGroup();

        Log.d(TAG, "onScrollEnd: Group title: " + group.getTitle());

        continueGroup(group);
    }

    @Override
    public boolean hasPendingActions() {
        return RxHelper.isAnyActionRunning(mScrollAction, mUpdateAction);
    }

    public static boolean canOpenChannel(Video item) {
        if (item == null) {
            return false;
        }

        return item.videoId != null || item.channelId != null || item.belongsToChannelUploads();
    }

    public void openChannel(Video item) {
        if (ChildMode.denyView(getContext(), ChannelView.class)) {
            return;
        }

        mChannel = item;
        extractChannelId(item, this::openChannelById);
    }

    public void openChannel(String channelId) {
        if (ChildMode.denyView(getContext(), ChannelView.class)) {
            return;
        }

        if (channelId != null && mChannel != null && !channelId.equals(mChannel.channelId)) {
            mChannel = null;
        }

        openChannelById(channelId);
    }

    private void openChannelById(String channelId) {
        if (channelId == null) {
            return;
        }

        disposeActions();

        mChannelId = channelId;

        if (getView() != null) {
            getView().clear();
            updateRows(obtainChannelObservable(channelId));
        }

        getViewManager().startView(ChannelView.class);
    }

    public String getChannelId() {
        return mChannel != null && mChannel.channelId != null ? mChannel.channelId : mChannelId;
    }

    public void setChannelId(String channelId) {
        mChannelId = channelId;
    }

    public Video getChannel() {
        return mChannel;
    }

    public void setChannel(Video channel) {
        mChannel = channel;
    }

    public boolean isLoadFailed() {
        return mLoadFailed;
    }

    public void retry() {
        String channelId = mChannelId != null ? mChannelId : getChannelId();

        if (getView() == null || channelId == null) {
            return;
        }

        getView().clear();
        updateRows(obtainChannelObservable(channelId));
    }

    private void disposeActions() {
        RxHelper.disposeActions(mUpdateAction, mScrollAction);
        getServiceManager().disposeActions();
        mSortIdx = 0;
        mBrowseProcessor.dispose();
    }

    private void updateRows(Observable<List<MediaGroup>> group) {
        Log.d(TAG, "updateRows: Start loading...");

        disposeActions();

        mLoadFailed = false;

        if (getView() != null) {
            getView().showProgressBar(true);
        }

        boolean[] received = {false};

        mUpdateAction = group
                .subscribe(
                        mediaGroups -> {
                            received[0] = true;
                            updateRows(mediaGroups);
                        },
                        error -> {
                            Log.e(TAG, "updateRows error: %s", error.getMessage());
                            mLoadFailed = true;
                            if (getView() != null) {
                                getView().showProgressBar(false);
                            }
                        },
                        () -> {
                            if (!received[0]) {
                                Log.e(TAG, "updateRows: The channel is empty");
                                mLoadFailed = true;
                            }
                            if (getView() != null) {
                                getView().showProgressBar(false);
                            }
                        }
                 );
    }

    public Observable<List<MediaGroup>> obtainChannelObservable(String channelId) {
        return getContentService().getChannelObserve(channelId);
    }

    public void updateRows(List<MediaGroup> mediaGroups) {
        if (getView() == null) {
            mChannelId = null;
            mPendingGroups.add(mediaGroups);
            getViewManager().startView(ChannelView.class);
            return;
        }

        getViewManager().startView(ChannelView.class);

        for (MediaGroup mediaGroup : mediaGroups) {
            if (mediaGroup.getMediaItems() == null) {
                Log.e(TAG, "updateRowsHeader: MediaGroup is empty. Group Name: " + mediaGroup.getTitle());
                continue;
            }

            VideoGroup group = VideoGroup.from(mediaGroup);
            getView().update(group);
            mBrowseProcessor.process(group);
        }

        getView().showProgressBar(false);
    }

    private void continueGroup(VideoGroup group) {
        boolean scrollInProgress = mScrollAction != null && !mScrollAction.isDisposed();

        if (scrollInProgress) {
            return;
        }

        if (getView() == null) {
            Log.e(TAG, "Can't continue group. The view is null.");
            return;
        }

        if (group == null) {
            Log.e(TAG, "Can't continue group. The group is null.");
            return;
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle());

        MediaGroup mediaGroup = group.getMediaGroup();
        if (mediaGroup == null || mediaGroup.getNextPageKey() == null) {
            return;
        }

        getView().showProgressBar(true);
        mScrollAction = getContentService().continueGroupObserve(mediaGroup)
                .subscribe(
                        continueMediaGroup -> {
                            VideoGroup newGroup = VideoGroup.from(group, continueMediaGroup);
                            if (!continueMediaGroup.isEmpty() && getView() != null) {
                                getView().update(newGroup);
                                mBrowseProcessor.process(newGroup);
                            }
                        },
                        error -> {
                            Log.e(TAG, "continueGroup error: %s", error.getMessage());
                            if (getView() != null) {
                                getView().showProgressBar(false);
                            }
                        },
                        () -> {
                            if (getView() != null) {
                                getView().showProgressBar(false);
                            }
                        }
                );
    }

    private void moveToTopIfNeeded(List<MediaGroup> mediaGroups) {
        moveToTop(mediaGroups, R.string.playlists_row_name);
        moveToTop(mediaGroups, R.string.popular_uploads_row_name);
        moveToTop(mediaGroups, R.string.uploads_row_name);
        moveToTop(mediaGroups, R.string.live_now_row_name);
    }

    private void moveToTop(List<MediaGroup> mediaGroups, int rowNameResId) {
        if (rowNameResId <= 0) {
            return;
        }

        String rowName = getContext().getString(rowNameResId);

        List<MediaGroup> group = Helpers.removeIf(mediaGroups, value -> rowName.equals(value.getTitle()));

        if (group != null) {
            mediaGroups.addAll(0, group);
        }
    }

    public void clear() {
        if (getView() != null) {
            getView().clear();
        }
        mChannel = null;
        mChannelId = null;
    }

    private void extractChannelId(Video item, OnChannelId callback) {
        if (item != null) {
            if (item.channelId != null) {
                callback.onChannelId(item.channelId);
            } else if (item.videoId != null) {
                LoadingManager.showLoading(getContext(), true);
                getServiceManager().loadMetadata(item, metadata -> {
                    LoadingManager.showLoading(getContext(), false);
                    callback.onChannelId(metadata.getChannelId());
                    item.channelId = metadata.getChannelId();
                },
                e -> LoadingManager.showLoading(getContext(), false),
                () -> LoadingManager.showLoading(getContext(), false));
            } else if (item.belongsToChannelUploads()) {
                LoadingManager.showLoading(getContext(), true);
                ChannelUploadsPresenter.instance(getContext())
                        .obtainGroup(item, group -> {
                            LoadingManager.showLoading(getContext(), false);
                            if (group.getChannelId() == null) {
                                List<MediaItem> mediaItems = group.getMediaItems();

                                MediaItem first = Helpers.findFirst(mediaItems, mediaItem -> Helpers.startsWith(mediaItem.getAuthor(), item.getAuthor()));

                                if (first == null && mediaItems != null && !mediaItems.isEmpty()) {
                                    first = mediaItems.get(0);
                                }

                                if (first != null) {
                                    extractChannelId(Video.from(first), callback);
                                }

                                return;
                            }

                            callback.onChannelId(group.getChannelId());
                            item.channelId = group.getChannelId();
                        },
                        e -> LoadingManager.showLoading(getContext(), false),
                        () -> LoadingManager.showLoading(getContext(), false));
            }
        }
    }

    public void onSearchSettingsClicked() {
        Observable<List<MediaGroup>> sorting = getContentService().getChannelSortingOptionsObserve(getChannelId());
        Disposable result = sorting.subscribe(
                items -> {
                    AppDialogPresenter dialogPresenter = AppDialogPresenter.instance(getContext());
                    List<OptionItem> options = new ArrayList<>();
                    int idx = 0;
                    for (MediaGroup group : items) {
                        final int tempIdx = idx;
                        options.add(UiOptionItem.from(group.getTitle(), item -> {
                            Observable<MediaGroup> continuation = getContentService().continueGroupObserve(group);
                            Disposable result2 = continuation.subscribe(mediaGroup -> {
                                if (getView() == null) {
                                    return;
                                }

                                VideoGroup replace = VideoGroup.from(mediaGroup);
                                replace.setId(144);
                                replace.setPosition(0);
                                replace.setAction(VideoGroup.ACTION_REPLACE);
                                getView().update(replace);
                                mSortIdx = tempIdx;
                            });
                        }, mSortIdx == idx));
                        idx++;
                    }
                    dialogPresenter.appendRadioCategory(getContext().getString(R.string.search_sorting), options);
                    dialogPresenter.setKicker("");
                    dialogPresenter.showDialog();
                },
                error -> Log.e(TAG, "onSearchSettingsClicked error: %s", error.getMessage())
        );
    }

    public boolean onSearchSubmit(String query) {
        return onSearchSubmit(query, null);
    }

    public boolean onSearchSubmit(String query, Runnable onNothing) {
        Observable<MediaGroup> search = getContentService().getChannelSearchObserve(getChannelId(), query);
        Disposable result = search.subscribe(
                items -> {
                    if (getView() == null) {
                        return;
                    }

                    VideoGroup update = VideoGroup.from(items);

                    if (update.isEmpty()) {
                        MessageHelpers.showMessage(getContext(), R.string.nothing_found);
                        runIfPresent(onNothing);
                        return;
                    }

                    update.setId(112);
                    update.setPosition(0);
                    update.setAction(VideoGroup.ACTION_REPLACE);
                    getView().update(update);
                    getView().setPosition(1);
                },
                error -> {
                    Log.e(TAG, "onSearchSubmit error: %s", error.getMessage());
                    if (getView() != null) {
                        runIfPresent(onNothing);
                    }
                }
        );

        return true;
    }

    private static void runIfPresent(Runnable callback) {
        if (callback != null) {
            callback.run();
        }
    }
}
