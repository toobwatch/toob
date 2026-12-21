package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import android.graphics.drawable.Drawable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Action;
import watch.toob.tv.R;

public class ShareAction extends Action {
    public ShareAction(Context context) {
        super(R.id.action_share);
        Drawable uncoloredDrawable = ContextCompat.getDrawable(context, R.drawable.action_share);

        setIcon(uncoloredDrawable);
        setLabel1(context.getString(
                R.string.share_link));
    }
}
