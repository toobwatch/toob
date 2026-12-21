package watch.toob.common.misc;

import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.data.VideoGroup;

public interface BrowseProcessor {
    interface OnItemReady {
        void onItemReady(Video video);
    }
    void process(VideoGroup videoGroup);
    void dispose();
}
