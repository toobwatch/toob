package watch.toob.mediaserviceinterfaces.data;

public interface EndScreenItem {
    int TYPE_VIDEO = 0;
    int TYPE_PLAYLIST = 1;
    int TYPE_CHANNEL = 2;
    int TYPE_LINK = 3;

    int getType();
    String getTitle();

    String getMetadata();

    String getBadge();
    String getImageUrl();
    String getVideoId();

    String getPlaylistId();
    String getChannelId();

    String getUrl();

    boolean isSubscribe();

    float getLeft();

    float getTop();

    float getWidth();

    float getAspectRatio();

    long getStartMs();

    long getEndMs();
}
