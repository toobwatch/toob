package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import watch.toob.tv.R;

public class RotateAction extends TwoStateAction {
    public RotateAction(Context context) {
        super(context, R.id.action_rotate, R.drawable.action_rotate);

        String[] labels = new String[2];
        labels[INDEX_OFF] = context.getString(R.string.video_rotate);
        labels[INDEX_ON] = context.getString(R.string.video_rotate);
        setLabels(labels);
    }
}
