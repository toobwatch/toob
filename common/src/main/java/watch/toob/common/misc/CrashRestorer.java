package watch.toob.common.misc;

import android.content.Context;
import android.os.Bundle;

import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.playback.service.VideoStateService;
import watch.toob.common.app.models.playback.service.VideoStateService.State;
import watch.toob.common.app.presenters.PlaybackPresenter;
import watch.toob.common.app.views.ViewManager;

public class CrashRestorer {
    private static final String SELECTED_HEADER_INDEX = "SelectedHeaderIndex";
    private static final String SELECTED_VIDEO = "SelectedVideo";
    private static final String IS_PLAYER_IN_FOREGROUND = "IsPlayerInForeground";
    private int mSelectedHeaderIndex = -1;
    private Video mSelectedVideo;
    private boolean mIsPlayerInForeground;
    private final Context mContext;

    public interface OnRestoreHeader {
        void onRestore(int selectedHeaderIndex, Video selectedVideo);
    }

    public CrashRestorer(Context context, Bundle savedState) {
        mContext = context.getApplicationContext();
        init(savedState);
    }

    private void init(Bundle savedState) {
        if (savedState == null) {
            return;
        }

        mSelectedHeaderIndex = savedState.getInt(SELECTED_HEADER_INDEX, -1);
        mSelectedVideo = Video.fromString(savedState.getString(SELECTED_VIDEO));
        mIsPlayerInForeground = savedState.getBoolean(IS_PLAYER_IN_FOREGROUND, false);
    }

    public void persistHeaderIndex(Bundle outState, int selectedPosition) {
        if (selectedPosition == -1) {
            selectedPosition = mSelectedHeaderIndex;
        }

        outState.putInt(SELECTED_HEADER_INDEX, selectedPosition);
    }

    public void persistVideo(Bundle outState, Video currentVideo) {
        if (currentVideo == null) {
            currentVideo = mSelectedVideo;
        }

        if (currentVideo != null) {
            outState.putString(SELECTED_VIDEO, currentVideo.toString());
        }
        outState.putBoolean(IS_PLAYER_IN_FOREGROUND, ViewManager.instance(mContext).isPlayerInForeground());
    }

    public void restorePlayback() {
        if (mIsPlayerInForeground && PlaybackPresenter.instance(mContext).getPlayer() == null) {
            VideoStateService stateService = VideoStateService.instance(mContext);
            boolean isVideoStateSynced = mSelectedVideo == null || stateService.getByVideoId(mSelectedVideo.videoId) != null;
            State lastState = stateService.getLastState();
            openVideo(lastState != null && isVideoStateSynced ? lastState.video : mSelectedVideo);
        }

        mIsPlayerInForeground = false;
    }

    public void restoreHeader(OnRestoreHeader onRestoreHeader) {
        if (mSelectedHeaderIndex != -1) {
            onRestoreHeader.onRestore(mSelectedHeaderIndex, mSelectedVideo);
        }

        mSelectedHeaderIndex = -1;
    }

    private void openVideo(Video video) {
        if (video != null) {
            video.fromCrashRestorer = true;
        }

        PlaybackPresenter.instance(mContext).openVideo(video);
    }
}
