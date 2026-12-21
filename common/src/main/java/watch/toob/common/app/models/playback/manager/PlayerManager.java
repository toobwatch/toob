package watch.toob.common.app.models.playback.manager;

import watch.toob.common.app.models.data.Video;

public interface PlayerManager extends PlayerEngine, PlayerUI {
    void setVideo(Video item);
    Video getVideo();
    void finish();
    void finishReally();
    void showBackground(String url);
    void showBackgroundColor(int colorResId);
    void resetPlayerState();
    boolean isEmbed();
    boolean isEmbedMuted();
}
