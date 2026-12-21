package watch.toob.common.app.models.playback.listener;

import com.google.android.exoplayer2.ExoPlaybackException;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.exoplayer.selector.FormatItem;
import watch.toob.common.exoplayer.selector.TrackSelectorManager;

public interface PlayerEngineEventListener {
    int ERROR_TYPE_SOURCE = ExoPlaybackException.TYPE_SOURCE;
    int ERROR_TYPE_RENDERER = ExoPlaybackException.TYPE_RENDERER;
    int ERROR_TYPE_UNEXPECTED = ExoPlaybackException.TYPE_UNEXPECTED;
    int ERROR_TYPE_REMOTE = ExoPlaybackException.TYPE_REMOTE;
    int ERROR_TYPE_OUT_OF_MEMORY = ExoPlaybackException.TYPE_OUT_OF_MEMORY;
    int RENDERER_INDEX_UNKNOWN = TrackSelectorManager.RENDERER_INDEX_UNKNOWN;
    int RENDERER_INDEX_VIDEO = TrackSelectorManager.RENDERER_INDEX_VIDEO;
    int RENDERER_INDEX_AUDIO = TrackSelectorManager.RENDERER_INDEX_AUDIO;
    int RENDERER_INDEX_SUBTITLE = TrackSelectorManager.RENDERER_INDEX_SUBTITLE;
    void onPlay();
    void onPause();
    void onPlayEnd();
    void onBuffering();
    void onSeekEnd();
    void onSeekPositionChanged(long positionMs);
    void onSpeedChanged(float speed);
    void onSourceChanged(Video item);
    void onVideoLoaded(Video item);
    void onEngineInitialized();
    void onEngineReleased();
    void onEngineError(int type, int rendererIndex, Throwable error);
    void onTrackChanged(FormatItem track);
    void onTrackSelected(FormatItem track);
}
