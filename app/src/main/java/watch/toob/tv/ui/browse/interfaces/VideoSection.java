package watch.toob.tv.ui.browse.interfaces;

import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.data.VideoGroup;

public interface VideoSection extends Section {
    void update(VideoGroup group);
    int getPosition();
    void setPosition(int index);
    void selectItem(Video item);
}
