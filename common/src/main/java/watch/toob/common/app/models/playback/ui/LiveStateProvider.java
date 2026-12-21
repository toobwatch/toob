package watch.toob.common.app.models.playback.ui;

public interface LiveStateProvider {
    long getLiveDurationMs();

    long getLiveStartMs();

    boolean isSeekBlocked();
}
