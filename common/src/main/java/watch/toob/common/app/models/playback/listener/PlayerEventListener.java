package watch.toob.common.app.models.playback.listener;

import watch.toob.mediaserviceinterfaces.data.MediaItemMetadata;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.playback.manager.PlayerManager;
import watch.toob.common.misc.TickleManager.TickleListener;

public interface PlayerEventListener extends PlayerUiEventListener, PlayerEngineEventListener, ViewEventListener, TickleListener {
    void onNewVideo(Video item);
    void onMetadata(MediaItemMetadata metadata);
    void onInit();
    void onFinish();
}
