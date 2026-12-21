package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import watch.toob.tv.R;

public class SubscribeAction extends TwoStateAction {
    public SubscribeAction(Context context) {
        super(context, R.id.action_subscribe, R.drawable.action_subscribe);

        String[] labels = new String[2];
        labels[INDEX_OFF] = context.getString(R.string.unsubscribed_from_channel);
        labels[INDEX_ON] = context.getString(R.string.subscribed_to_channel);
        setLabels(labels);
    }
}
