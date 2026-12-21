package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import watch.toob.tv.R;

public class ContentBlockAction extends TwoStateAction {
    public ContentBlockAction(Context context) {
        super(context, R.id.action_content_block, R.drawable.action_content_block);

        String label = context.getString(R.string.content_block_provider);
        String[] labels = new String[2];
        labels[INDEX_OFF] = label;
        labels[INDEX_ON] = label;
        setLabels(labels);
    }
}
