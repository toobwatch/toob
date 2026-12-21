package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import watch.toob.tv.R;

public class FlipAction extends TwoStateAction {
    public FlipAction(Context context) {
        super(context, R.id.action_flip, R.drawable.action_flip);

        String[] labels = new String[2];
        labels[INDEX_OFF] = context.getString(R.string.video_flip);
        labels[INDEX_ON] = context.getString(R.string.video_flip);
        setLabels(labels);
    }
}
