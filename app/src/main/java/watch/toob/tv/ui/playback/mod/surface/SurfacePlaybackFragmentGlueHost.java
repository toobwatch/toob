package watch.toob.tv.ui.playback.mod.surface;

import android.view.SurfaceHolder;
import androidx.leanback.app.PlaybackSupportFragmentGlueHost;
import androidx.leanback.media.PlaybackGlue;
import androidx.leanback.media.PlaybackGlueHost;
import androidx.leanback.media.SurfaceHolderGlueHost;

public class SurfacePlaybackFragmentGlueHost extends PlaybackSupportFragmentGlueHost
        implements SurfaceHolderGlueHost {
    @SuppressWarnings("HidingField")
    private final SurfacePlaybackFragment mFragment;

    public SurfacePlaybackFragmentGlueHost(SurfacePlaybackFragment fragment) {
        super(fragment);
        this.mFragment = fragment;
    }

    @Override
    public void setSurfaceHolderCallback(SurfaceHolder.Callback callback) {
        mFragment.setSurfaceHolderCallback(callback);
    }

}
