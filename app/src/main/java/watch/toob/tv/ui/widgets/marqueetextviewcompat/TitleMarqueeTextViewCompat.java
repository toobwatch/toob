package watch.toob.tv.ui.widgets.marqueetextviewcompat;

import android.content.Context;
import android.util.AttributeSet;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.prefs.MainUIData;
import watch.toob.common.utils.Utils;

public class TitleMarqueeTextViewCompat extends MarqueeTextViewCompat {
    private final Runnable mUpdateMarquee = super::updateMarquee;

    public TitleMarqueeTextViewCompat(Context context) {
        super(context);
        init();
    }

    public TitleMarqueeTextViewCompat(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TitleMarqueeTextViewCompat(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    @Override
    public boolean isFocused() {
        return true;
    }

    @Override
    protected void updateMarquee() {
        Utils.postDelayed(mUpdateMarquee, 1_000);
    }

    private void init() {
        int maxWidth = getMaxWidth();

        if (maxWidth != -1) {
            float uiScale = MainUIData.instance(getContext()).getUIScale();

            if (!Helpers.floatEquals(uiScale, 1.0f)) {
                setMaxWidth((int) (maxWidth / uiScale / uiScale));
            }
        }
    }
}
