package watch.toob.common.exoplayer.controller;

import watch.toob.common.app.models.data.Video;

public interface PlayerView {
    void setQualityInfo(String info);
    void setVideo(Video video);
}
