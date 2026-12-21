package watch.toob.tv.ui.playback.actions;

import android.content.Context;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.PlaybackControlsRow.MultiAction;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.utils.Utils;
import watch.toob.tv.R;

public class TwoStateAction extends MultiAction {
    public static final int INDEX_OFF = 0;

    public static final int INDEX_ON = 1;

    private final Context mContext;
    private TwoStateAction mBoundAction;
    private final boolean mEnableLongPressMsg;

    public TwoStateAction(Context context, int actionId, int offIconResId) {
        this(context, actionId, offIconResId, true);
    }

    public TwoStateAction(Context context, int actionId, int offIconResId, boolean enableLongPressMsg) {
        this(context, actionId, offIconResId, ActionHelpers.getIconHighlightColor(context), enableLongPressMsg);
    }

    public TwoStateAction(Context context, int actionId, int offIconResId, int highlightColor) {
        this(context, actionId, offIconResId, highlightColor, true);
    }

    public TwoStateAction(Context context, int actionId, int offIconResId, int highlightColor, boolean enableLongPressMsg) {
        super(actionId);

        mContext = context;
        Drawable[] drawables = new Drawable[2];
        BitmapDrawable offDrawable = (BitmapDrawable) ContextCompat.getDrawable(context, offIconResId);
        drawables[INDEX_OFF] = offDrawable;
        drawables[INDEX_ON] = offDrawable == null ? null
                : new BitmapDrawable(context.getResources(),
                ActionHelpers.createBitmap(offDrawable.getBitmap(), highlightColor));
        setDrawables(drawables);

        String[] labels = new String[drawables.length];
        String simpleName = Helpers.getSimpleClassName(getClass().getSimpleName());
        labels[INDEX_OFF] = simpleName + " Off";
        labels[INDEX_ON] = simpleName + " On";
        setLabels(labels);

        setIndex(INDEX_OFF);

        mEnableLongPressMsg = enableLongPressMsg;
    }

    @Override
    public void setIndex(int index) {
        super.setIndex(index);

        if (index == INDEX_ON && mBoundAction != null) {
            mBoundAction.setIndex(INDEX_OFF);
        }
    }

    public TwoStateAction getBoundAction() {
        return mBoundAction;
    }

    public void setBoundAction(TwoStateAction boundAction) {
        mBoundAction = boundAction;
    }

}
