package watch.toob.common.app.presenters.dialogs.menu;

import android.content.Context;
import watch.toob.mediaserviceinterfaces.MediaItemService;
import watch.toob.mediaserviceinterfaces.data.MediaGroup;
import watch.toob.mediaserviceinterfaces.data.MediaItem;
import watch.toob.mediaserviceinterfaces.data.PlaylistInfo;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.common.R;
import watch.toob.common.app.models.data.BrowseSection;
import watch.toob.common.app.models.data.SimpleMediaItem;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.local.LocalNotices;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.BrowsePresenter;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter;
import watch.toob.common.app.presenters.dialogs.AppUpdatePresenter;
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback;
import watch.toob.common.app.presenters.service.SidebarService;
import watch.toob.common.misc.ChildMode;
import watch.toob.common.misc.MediaServiceManager;
import watch.toob.common.prefs.BlockedChannelData;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.prefs.MainUIData;
import watch.toob.common.utils.AppDialogUtil;
import watch.toob.common.utils.SimpleEditDialog;
import watch.toob.youtubeapi.service.YouTubeMediaItemService;
import watch.toob.youtubeapi.service.YouTubeServiceManager;
import io.reactivex.Observable;

import java.util.List;

public abstract class BaseMenuPresenter extends BasePresenter<Void> {
    private final MediaServiceManager mServiceManager;
    private boolean mIsPinToSidebarEnabled;
    private boolean mIsSaveRemovePlaylistEnabled;
    private boolean mIsCreatePlaylistEnabled;
    private boolean mIsAccountSelectionEnabled;
    private boolean mIsAddToNewPlaylistEnabled;
    private boolean mIsToggleHistoryEnabled;
    private boolean mIsClearHistoryEnabled;
    private boolean mIsUpdateCheckEnabled;
    private boolean mIsExcludeFromContentBlockEnabled;
    private boolean mIsRenamePlaylistEnabled;

    protected BaseMenuPresenter(Context context) {
        super(context);
        mServiceManager = MediaServiceManager.instance();
        updateEnabledMenuItems();
    }

    protected abstract Video getVideo();
    protected BrowseSection getSection() { return null; }
    protected abstract AppDialogPresenter getDialogPresenter();
    protected abstract VideoMenuCallback getCallback();

    protected static String getKicker(Video video) {
        String author = video != null && (video.author != null || video.hasVideo()) ? video.getAuthor() : null;

        if (author == null || author.startsWith("@") || Helpers.equals(author, video.getTitle())) {
            return "";
        }

        if (video.author == null) {
            for (char symbol : author.toCharArray()) {
                if (Character.isDigit(symbol)) {
                    return "";
                }
            }
        }

        return author;
    }

    public void closeDialog() {
        if (getDialogPresenter() != null) {
            getDialogPresenter().closeDialog();
        }
        MessageHelpers.cancelToasts();
    }

    protected void appendFavoriteButton() {
        Video original = getVideo();

        if (!mIsPinToSidebarEnabled || original == null || original.isChapter || ChildMode.isMenuItemBlocked(getContext(), MainUIData.MENU_ITEM_PIN_TO_SIDEBAR)) {
            return;
        }

        SidebarService favorites = SidebarService.instance(getContext());

        if (!original.hasVideo() && (original.hasPlaylist() || original.isPlaylistAsChannel())) {
            String id = SidebarService.favoriteId(original);

            if (id == null || id.startsWith("RD")) {
                return;
            }

            appendFavoriteButton(original, favorites.isFavorite(original), R.string.toob_fav_pin_playlist, R.string.toob_fav_unpin_playlist,
                    () -> toggleFavorite(original));
            return;
        }

        if (!original.hasVideo() && !BlockedChannelData.isChannelId(original.channelId)) {
            return;
        }

        Video channel = createFavoriteChannel(original.channelId, original.getAuthor(), original.hasVideo() ? null : original.cardImageUrl);
        boolean isKnown = BlockedChannelData.isChannelId(original.channelId);
        Video pinned = isKnown ? (favorites.isFavorite(channel) ? channel : null) : favorites.findFavoriteChannel(channel.title);

        appendFavoriteButton(original, pinned != null, R.string.toob_fav_pin_channel, R.string.toob_fav_unpin_channel, () -> {
            if (pinned != null || !original.hasVideo()) {
                toggleFavorite(pinned != null ? pinned : channel);
            } else {
                loadFavoriteChannel(original, channel);
            }
        });
    }

    private void appendFavoriteButton(Video original, boolean isPinned, int pinResId, int unpinResId, Runnable onClick) {
        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(getContext().getString(isPinned ? unpinResId : pinResId), optionItem -> {
                    closeDialog();
                    onClick.run();
                }));
    }

    private void loadFavoriteChannel(Video original, Video channel) {
        MessageHelpers.showMessage(getContext(), R.string.wait_data_loading);

        mServiceManager.loadMetadata(original, metadata -> {
            if (BlockedChannelData.isChannelId(metadata.getChannelId())) {
                pinFavorite(createFavoriteChannel(metadata.getChannelId(), Helpers.firstNonNull(metadata.getAuthor(), channel.title), metadata.getAuthorImageUrl()));
            } else {
                pinKnownChannel(channel);
            }
        }, error -> pinKnownChannel(channel), null);
    }

    private void pinKnownChannel(Video channel) {
        if (BlockedChannelData.isChannelId(channel.channelId) && channel.title != null) {
            pinFavorite(channel);
        } else {
            MessageHelpers.showMessage(getContext(), R.string.msg_player_unknown_error);
        }
    }

    private void toggleFavorite(Video item) {
        SidebarService favorites = SidebarService.instance(getContext());

        if (favorites.isFavorite(item)) {
            favorites.removeFavorite(item);
            LocalNotices.show(getContext(), R.string.toob_fav_unpinned, LocalNotices.Kind.UNPINNED);
        } else {
            pinFavorite(item);
        }
    }

    private void pinFavorite(Video item) {
        MessageHelpers.cancelToasts();
        SidebarService favorites = SidebarService.instance(getContext());

        if (favorites.isFavorite(item)) {
            LocalNotices.show(getContext(), R.string.toob_fav_already, LocalNotices.Kind.PINNED);
            return;
        }

        favorites.addFavorite(item);
        LocalNotices.show(getContext(), R.string.toob_fav_pinned, LocalNotices.Kind.PINNED);
    }

    private static Video createFavoriteChannel(String channelId, String title, String imageUrl) {
        Video channel = new Video();
        channel.channelId = channelId;
        channel.title = title;
        channel.cardImageUrl = imageUrl;
        channel.itemType = MediaItem.TYPE_CHANNEL;
        return channel;
    }

    protected void appendTogglePinVideoToSidebarButton() {
        if (!mIsPinToSidebarEnabled) {
            return;
        }

        Video original = getVideo();

        if (original == null || (!original.hasPlaylist() && !original.hasVideo() && !original.hasReloadPageKey() && !original.hasChannel())) {
            return;
        }

        boolean isPlaylist = original.hasPlaylist() || original.isPlaylistAsChannel() || (original.hasNestedItems() && original.belongsToUserPlaylists());
        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(
                        getContext().getString(isPlaylist ? R.string.pin_playlist : R.string.pin_channel),
                        optionItem -> {
                            if (original.hasPlaylist()) {
                                togglePinToSidebar(createPinnedPlaylist(original));
                            } else if (original.hasVideo()) {
                                MessageHelpers.showMessage(getContext(), R.string.wait_data_loading);

                                mServiceManager.loadMetadata(
                                        original,
                                        metadata -> {
                                            Video video = Video.from(original);
                                            video.sync(metadata);
                                            togglePinToSidebar(createPinnedChannel(video));
                                        }
                                );
                            } else {
                                togglePinToSidebar(createPinnedChannel(original));
                            }
                        }));
    }
    
    private void togglePinToSidebar(Video section) {
        BrowsePresenter presenter = BrowsePresenter.instance(getContext());

        boolean isItemPinned = presenter.isItemPinned(section);

        if (isItemPinned && section.getGroup() == null) {
            presenter.unpinItem(section);
            MessageHelpers.showMessage(getContext(), getContext().getString(R.string.unpinned_from_sidebar));
        } else {
            presenter.pinItem(section);
            section.setGroup(null);
            MessageHelpers.showMessage(getContext(), getContext().getString(R.string.pinned_to_sidebar));
        }
    }

    private static Video createPinnedPlaylist(Video video) {
        if (video == null) {
            return null;
        }

        Video section = Video.from(video);
        section.videoId = section.channelId = section.reloadPageKey = null;
        section.title = video.createPlaylistTitle();

        return section;
    }

    private static Video createPinnedChannel(Video video) {
        if (video == null) {
            return null;
        }

        Video section = Video.from(video);
        section.videoId = section.playlistId = section.playlistParams = null;
        section.title = video.createChannelTitle();

        return section;
    }

    protected void appendUnpinVideoFromSidebarButton() {
        if (!mIsPinToSidebarEnabled) {
            return;
        }

        Video video = getVideo();

        if (video == null || (!video.hasPlaylist() && !video.hasReloadPageKey() && !video.hasChannel())) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(getContext().getString(R.string.unpin_from_sidebar),
                        optionItem -> {
                            togglePinToSidebar(video);
                            closeDialog();
                        }));
    }

    protected void appendUnpinSectionFromSidebarButton() {
        if (!mIsPinToSidebarEnabled) {
            return;
        }

        BrowseSection section = getSection();

        if (section == null || section.getId() == MediaGroup.TYPE_SETTINGS || getVideo() != null) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(getContext().getString(R.string.unpin_from_sidebar),
                        optionItem -> {
                            BrowsePresenter.instance(getContext()).enableSection(section.getId(), false);
                            closeDialog();
                        }));
    }

    protected void appendAccountSelectionButton() {
        if (!mIsAccountSelectionEnabled) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(
                        getContext().getString(R.string.dialog_account_list),
                        optionItem -> AccountSelectionPresenter.instance(getContext()).show(true)
                ));
    }

    protected void appendSaveRemovePlaylistButton() {
        if (!mIsSaveRemovePlaylistEnabled) {
            return;
        }

        Video original = getVideo();

        if (original == null || (!original.hasPlaylist() && !original.isPlaylistAsChannel() && !original.belongsToUserPlaylists())) {
            return;
        }

        if (!original.belongsToUserPlaylists() && !YouTubeServiceManager.instance().getSignInService().isSigned()) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(
                        getContext().getString(original.belongsToUserPlaylists()? R.string.remove_playlist : R.string.save_playlist),
                        optionItem -> {
                            if (original.hasPlaylist()) {
                                syncToggleSaveRemovePlaylist(original, null);
                            } else if (original.belongsToUserPlaylists()) {
                                mServiceManager.loadChannelUploads(
                                        original,
                                        mediaGroup -> {
                                            String playlistId = getFirstPlaylistId(mediaGroup);

                                            if (playlistId != null) {
                                                syncToggleSaveRemovePlaylist(original, playlistId);
                                            } else {
                                                mServiceManager.getPlaylistInfos(playlistInfos -> {
                                                    List<PlaylistInfo> infos = Helpers.filter(playlistInfos, value -> Helpers.equals(
                                                            value.getTitle(), original.getTitle()));

                                                    String playlistId2 = null;

                                                    if (infos != null && infos.size() == 1) {
                                                        playlistId2 = infos.get(0).getPlaylistId();
                                                    }

                                                    syncToggleSaveRemovePlaylist(original, playlistId2);
                                                });
                                            }
                                        }
                                );
                            } else {
                                mServiceManager.loadChannelPlaylist(
                                        original,
                                        mediaGroup -> syncToggleSaveRemovePlaylist(original, getFirstPlaylistId(mediaGroup))
                                );
                            }
                        }
                ));
    }

    private void syncToggleSaveRemovePlaylist(Video original, String playlistId) {
        Video video = Video.from(original);

        if (original.getGroup() != null && original.belongsToSamePlaylistGroup()) {
            video.title = original.getGroup().getTitle();
        }

        if (!original.hasPlaylist() && playlistId != null) {
            video.playlistId = playlistId;
        }

        toggleSaveRemovePlaylist(video);
    }

    private void toggleSaveRemovePlaylist(Video video) {
        if (!video.belongsToUserPlaylists()) {
            savePlaylist(video);
            return;
        }

        mServiceManager.loadPlaylists(video, group -> {
            if (group.getMediaItems() == null)
                return;

            boolean isSaved = false;

            for (MediaItem playlist : group.getMediaItems()) {
                if (playlist.getTitle().contains(video.getTitle())) {
                    isSaved = true;
                    break;
                }
            }

            if (isSaved && video.belongsToUserPlaylists()) {
                if (video.playlistId == null) {
                    MessageHelpers.showMessage(getContext(), R.string.cant_delete_empty_playlist);
                } else {
                    AppDialogUtil.showConfirmationDialog(getContext(), getContext().getString(R.string.remove_playlist_fmt, video.title), () -> {
                        removePlaylist(video);
                        closeDialog();
                    });
                }
            } else {
                savePlaylist(video);
            }
        });
    }

    private void removePlaylist(Video video) {
        MediaItemService manager = YouTubeMediaItemService.instance();
        Observable<Void> action = manager.removePlaylistObserve(video.playlistId);
        RxHelper.execute(action,
                (error) -> MessageHelpers.showMessage(getContext(), error.getLocalizedMessage()),
                () -> {
                    if (getCallback() != null) {
                        getCallback().onItemAction(getVideo(), VideoMenuCallback.ACTION_REMOVE);
                    }
                    GeneralData.instance(getContext()).setPlaylistOrder(video.playlistId, -1);
                    MessageHelpers.showMessage(getContext(), getContext().getString(R.string.removed_from_playlists));
                }
        );
    }

    private void savePlaylist(Video video) {
        MediaItemService manager = YouTubeMediaItemService.instance();

        if (video.playlistId == null && (video.mediaItem == null || video.mediaItem.getPlaylistId() == null)) {
            MessageHelpers.showMessage(getContext(), R.string.toob_playlist_save_failed);
            return;
        }

        Observable<Void> action = video.mediaItem != null && video.mediaItem.getPlaylistId() != null ? manager.savePlaylistObserve(video.mediaItem) : manager.savePlaylistObserve(video.playlistId);
        RxHelper.execute(action,
                (error) -> MessageHelpers.showMessage(getContext(), R.string.toob_playlist_save_failed),
                () -> MessageHelpers.showMessage(getContext(), getContext().getString(R.string.saved_to_playlists))
        );
    }

    private String getFirstPlaylistId(MediaGroup mediaGroup) {
        if (mediaGroup != null && mediaGroup.getMediaItems() != null && !mediaGroup.getMediaItems().isEmpty()) {
            MediaItem first = mediaGroup.getMediaItems().get(0);
            return first.getPlaylistId();
        }

        return null;
    }

    protected void appendCreatePlaylistButton() {
        if (!mIsCreatePlaylistEnabled) {
            return;
        }

        Video original = getVideo() != null ? getVideo() : new Video();

        BrowsePresenter presenter = BrowsePresenter.instance(getContext());

        if (original.hasVideo() || !(presenter.isPlaylistsSection() && presenter.inForeground())) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(
                        getContext().getString(R.string.create_playlist),
                        optionItem -> showCreatePlaylistDialog(original)
                        ));
    }

    protected void appendAddToNewPlaylistButton() {
        if (!mIsAddToNewPlaylistEnabled) {
            return;
        }

        Video original = getVideo() != null ? getVideo() : new Video();

        if (!original.hasVideo()) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(
                        getContext().getString(R.string.add_video_to_new_playlist),
                        optionItem -> showCreatePlaylistDialog(original)
                ));
    }

    private void showCreatePlaylistDialog(Video video) {
        closeDialog();

        if (!getSignInService().isSigned()) {
            MessageHelpers.showMessage(getContext(), R.string.msg_signed_users_only);
            return;
        }

        SimpleEditDialog.show(
                getContext(),
                getContext().getString(R.string.create_playlist),
                getContext().getString(R.string.create_playlist_note),
                null,
                newValue -> {
                    MediaItemService manager = YouTubeMediaItemService.instance();
                    MediaItem mediaItem = null;
                    if (video.hasVideo()) {
                        mediaItem = video.mediaItem != null ? video.mediaItem : SimpleMediaItem.from(video);
                    }
                    Observable<Void> action =
                            manager.createPlaylistObserve(newValue, mediaItem);
                    RxHelper.execute(
                            action,
                            (error) -> MessageHelpers.showMessage(getContext(), R.string.toob_playlist_create_failed),
                            () -> {
                                if (!video.hasVideo()) {
                                    BrowsePresenter.instance(getContext()).refresh();
                                } else {
                                    MessageHelpers.showMessage(getContext(), getContext().getString(R.string.saved_to_playlists));
                                }
                            }
                    );
                    return true;
                });
    }

    protected void appendRenamePlaylistButton() {
        if (!mIsRenamePlaylistEnabled) {
            return;
        }

        Video original = getVideo();

        BrowsePresenter presenter = BrowsePresenter.instance(getContext());

        if (original == null || !(presenter.isPlaylistsSection() && presenter.inForeground())) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(
                        getContext().getString(R.string.rename_playlist),
                        optionItem -> showRenamePlaylistDialog(original)
                ));
    }

    private void showRenamePlaylistDialog(Video video) {
        if (video.hasPlaylist()) {
            showRenamePlaylistDialogSimple(video);
        } else {
            showRenamePlaylistDialogUploads(video);
        }
    }

    private void showRenamePlaylistDialogUploads(Video video) {
        MessageHelpers.showMessage(getContext(), R.string.wait_data_loading);
        mServiceManager.loadChannelUploads(
                video,
                mediaGroup -> {
                    if (mediaGroup.getMediaItems() == null) {
                        return;
                    }

                    MediaItem firstItem = mediaGroup.getMediaItems().get(0);
                    video.playlistId = firstItem.getPlaylistId();

                    showRenamePlaylistDialogSimple(video);
                }
        );
    }

    private void showRenamePlaylistDialogSimple(Video video) {
        if (video.getPlaylistId() == null) {
            MessageHelpers.showMessage(getContext(), R.string.cant_rename_empty_playlist);
            return;
        }

        closeDialog();

        SimpleEditDialog.show(
                getContext(),
                getContext().getString(R.string.rename_playlist),
                video.getTitle(),
                newValue -> {
                    MediaItemService manager = YouTubeMediaItemService.instance();
                    Observable<Void> action = manager.renamePlaylistObserve(video.getPlaylistId(), newValue);
                    RxHelper.execute(
                            action,
                            (error) -> MessageHelpers.showMessage(getContext(), R.string.owned_playlist_warning),
                            () -> {
                                video.title = newValue;
                                BrowsePresenter.instance(getContext()).syncItem(video);
                            }
                    );
                    return true;
                });
    }

    protected void appendToggleHistoryButton() {
        if (!mIsToggleHistoryEnabled) {
            return;
        }

        Video original = getVideo();

        if (original != null && original.isChapter) {
            return;
        }

        if (getSection() != null && getSection().getId() != MediaGroup.TYPE_HISTORY) {
            return;
        }

        GeneralData generalData = GeneralData.instance(getContext());
        boolean enabled = generalData.getHistoryState() == GeneralData.HISTORY_ENABLED;

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(getContext().getString(enabled ? R.string.pause_history : R.string.resume_history),
                        optionItem -> {
                            mServiceManager.enableHistory(!enabled);
                            generalData.setHistoryState(enabled ? GeneralData.HISTORY_AUTO : GeneralData.HISTORY_ENABLED);
                            getDialogPresenter().closeDialog();
                        }));
    }

    protected void appendClearHistoryButton() {
        if (!mIsClearHistoryEnabled) {
            return;
        }

        BrowsePresenter presenter = BrowsePresenter.instance(getContext());

        if (!(presenter.isHistorySection() && presenter.inForeground())) {
            return;
        }

        getDialogPresenter().appendSingleButton(
                UiOptionItem.from(getContext().getString(R.string.clear_history),
                        optionItem -> AppDialogUtil.showConfirmationDialog(getContext(),
                                getContext().getString(R.string.clear_history), () -> {
                                    mServiceManager.clearHistory(getContext(), () -> {
                                        getDialogPresenter().closeDialog();
                                        presenter.refresh();
                                    });
                        })));
    }

    protected void appendUpdateCheckButton() {
        if (!mIsUpdateCheckEnabled) {
            return;
        }

        getDialogPresenter().appendSingleButton(UiOptionItem.from(
                getContext().getString(R.string.check_for_updates),
                option -> AppUpdatePresenter.instance(getContext()).start(true)));
    }

    protected void appendToggleExcludeFromContentBlockButton() {
        if (!mIsExcludeFromContentBlockEnabled) {
            return;
        }

        Video original = getVideo();

        if (original == null || !(original.hasChannel() || original.hasVideo())) {
            return;
        }

        getDialogPresenter().appendSingleButton(AppDialogUtil.createExcludeFromContentBlockButton(getContext(), original, mServiceManager, this::closeDialog));
    }

    protected void updateEnabledMenuItems() {
        MainUIData mainUIData = MainUIData.instance(getContext());
        
        mIsPinToSidebarEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_PIN_TO_SIDEBAR);
        mIsSaveRemovePlaylistEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST);
        mIsCreatePlaylistEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_CREATE_PLAYLIST);
        mIsRenamePlaylistEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_RENAME_PLAYLIST);
        mIsAccountSelectionEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_SELECT_ACCOUNT);
        mIsAddToNewPlaylistEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_ADD_TO_NEW_PLAYLIST);
        mIsToggleHistoryEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_TOGGLE_HISTORY);
        mIsClearHistoryEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_CLEAR_HISTORY);
        mIsUpdateCheckEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_UPDATE_CHECK);
        mIsExcludeFromContentBlockEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_ITEM_EXCLUDE_FROM_CONTENT_BLOCK);
    }
}
