package watch.toob.common.app.views;

import watch.toob.common.app.models.playback.manager.PlayerManager;
import watch.toob.common.app.models.playback.listener.PlayerEventListener;

public interface PlaybackView extends PlayerManager {
    void showProgressBar(boolean show);
}
