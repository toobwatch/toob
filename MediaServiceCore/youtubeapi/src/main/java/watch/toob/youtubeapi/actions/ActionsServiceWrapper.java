package watch.toob.youtubeapi.actions;

import watch.toob.youtubeapi.channelgroups.ChannelGroupServiceImpl;
import watch.toob.youtubeapi.notifications.NotificationStorage;
import watch.toob.youtubeapi.service.YouTubeSignInService;

public class ActionsServiceWrapper extends ActionsService {
    private static ActionsServiceWrapper sInstance;

    public static ActionsServiceWrapper instance() {
        if (sInstance == null) {
            sInstance = new ActionsServiceWrapper();
        }

        return sInstance;
    }

    @Override
    public void subscribe(String channelId, String params) {
        if (YouTubeSignInService.instance().isSigned()) {
            super.subscribe(channelId, params);
        }

        ChannelGroupServiceImpl.subscribe(true, channelId, null, null);
    }

    @Override
    public void unsubscribe(String channelId) {
        if (YouTubeSignInService.instance().isSigned()) {
            super.unsubscribe(channelId);
        }

        ChannelGroupServiceImpl.subscribe(false, channelId, null, null);
    }

    @Override
    public void setLike(String videoId) {
        super.setLike(videoId);

        NotificationStorage.setLike(true);
    }

    @Override
    public void removeLike(String videoId) {
        super.removeLike(videoId);

        NotificationStorage.setLike(false);
    }

    @Override
    public void setDislike(String videoId) {
        super.setDislike(videoId);

        NotificationStorage.setLike(false);
    }

    @Override
    public void removeDislike(String videoId) {
        super.removeDislike(videoId);

        NotificationStorage.setLike(true);
    }
}
