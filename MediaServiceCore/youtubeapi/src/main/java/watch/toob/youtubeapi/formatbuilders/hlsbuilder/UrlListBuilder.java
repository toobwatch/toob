package watch.toob.youtubeapi.formatbuilders.hlsbuilder;

import watch.toob.mediaserviceinterfaces.data.MediaFormat;

import java.util.List;

public interface UrlListBuilder {
    void append(MediaFormat mediaItem);
    boolean isEmpty();
    List<String> buildUriList();
}
