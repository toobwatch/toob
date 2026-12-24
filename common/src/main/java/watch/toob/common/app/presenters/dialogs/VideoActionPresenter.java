package watch.toob.common.app.presenters.dialogs;

import android.content.Context;

import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.common.R;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.presenters.ChannelUploadsPresenter;
import watch.toob.common.app.presenters.PlaybackPresenter;
import watch.toob.common.app.presenters.SearchPresenter;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.misc.MediaServiceManager;
import watch.toob.common.utils.LoadingManager;

public class VideoActionPresenter extends BasePresenter<Void> {
    private static final String TAG = VideoActionPresenter.class.getSimpleName();

    private VideoActionPresenter(Context context) {
        super(context);
    }

    public static VideoActionPresenter instance(Context context) {
        return new VideoActionPresenter(context);
    }

    public void apply(Video item) {
        if (item == null) {
            return;
        }

        if (item.hasVideo() && !item.isBadgePlaylistInChannel()) {
            PlaybackPresenter.instance(getContext()).openVideo(item);
        } else if (item.hasChannel() || (item.belongsToChannelUploads() && item.hasNestedItems())) {
            MediaServiceManager.chooseChannelPresenter(getContext(), item);
        } else if (item.hasPlaylist() || item.hasNestedItems()) {
            if (item.belongsToMusic()) {
                startFistPlaylistItem(item);
            } else {
                ChannelUploadsPresenter.instance(getContext()).openChannel(item);
            }
        } else if (item.isChapter) {
            PlaybackPresenter.instance(getContext()).setPosition(item.startTimeMs);
        } else if (item.searchQuery != null ) {
            SearchPresenter.instance(getContext()).startSearch(item.searchQuery);
        } else {
            MessageHelpers.showMessage(getContext(), R.string.toob_cant_open);
        }
    }

    private void startFistPlaylistItem(Video item) {
        LoadingManager.showLoading(getContext(), true);
        ChannelUploadsPresenter.instance(getContext()).obtainGroup(item, mediaGroup -> {
            LoadingManager.showLoading(getContext(), false);
            if (!mediaGroup.isEmpty()) {
                PlaybackPresenter.instance(getContext()).openVideo(Video.from(mediaGroup.getMediaItems().get(0)));
            }
        },
        e -> LoadingManager.showLoading(getContext(), false),
        () -> LoadingManager.showLoading(getContext(), false));
    }
}
