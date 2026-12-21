package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import watch.toob.tv.R;

public class ChatAction extends TwoStateAction {
    public ChatAction(Context context) {
        super(context, R.id.action_chat, R.drawable.action_chat);

        String[] labels = new String[2];
        labels[INDEX_OFF] = context.getString(R.string.open_chat);
        labels[INDEX_ON] = context.getString(R.string.open_chat);
        setLabels(labels);
    }
}
