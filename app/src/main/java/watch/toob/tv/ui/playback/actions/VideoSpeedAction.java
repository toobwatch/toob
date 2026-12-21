package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import watch.toob.tv.R;

public class VideoSpeedAction extends TwoStateAction {
    public VideoSpeedAction(Context context) {
        super(context, R.id.action_video_speed, R.drawable.action_video_speed);

        String[] labels = new String[2];
        labels[INDEX_OFF] = context.getString(R.string.action_video_speed);
        labels[INDEX_ON] = context.getString(R.string.action_video_speed);
        setLabels(labels);
    }
}
