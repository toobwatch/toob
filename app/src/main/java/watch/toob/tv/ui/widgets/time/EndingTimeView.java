package watch.toob.tv.ui.widgets.time;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;
import androidx.core.content.ContextCompat;

import watch.toob.sharedutils.helpers.DateHelper;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.app.presenters.PlaybackPresenter;
import watch.toob.common.app.views.PlaybackView;
import watch.toob.common.misc.TickleManager;
import watch.toob.common.misc.TickleManager.TickleListener;
import watch.toob.common.prefs.common.DataChangeBase.OnDataChange;
import watch.toob.common.prefs.PlayerData;
import watch.toob.tv.R;

@SuppressLint("AppCompatCustomView")
public class EndingTimeView extends TextView implements TickleListener, OnDataChange {
    private TickleManager mTickleManager;
    private PlayerData mPlayerData;
    private boolean mIconIsSet;

    public EndingTimeView(Context context) {
        super(context);
        init();
    }

    public EndingTimeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public EndingTimeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        mTickleManager = TickleManager.instance();
        mPlayerData = PlayerData.instance(getContext());
        updateListener();
    }

    private void setIcon() {
        Drawable drawable = ContextCompat.getDrawable(getContext(), R.drawable.icon_hourglass_bottom);
        if (drawable != null) {
            drawable.setBounds(3, 3, getLineHeight(), getLineHeight());
            setCompoundDrawables(drawable, null, null, null);
            mIconIsSet = true;
        }
    }

    private void updateListener() {
        if (getVisibility() == View.VISIBLE) {
            mTickleManager.addListener(this);
            mPlayerData.setOnChange(this);
        } else {
            mTickleManager.removeListener(this);
            mPlayerData.removeOnChange(this);
        }
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);

        updateListener();
    }

    @Override
    public void onDataChange() {
        update();
    }

    @Override
    public void onTickle() {
        update();
    }

    public void update() {
        if (getVisibility() == View.VISIBLE) {
            String endingTime = getEndingTime();

            setText(!TextUtils.isEmpty(endingTime) ? String.format("%s %s", Helpers.HOURGLASS, endingTime) : null);

        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();

        mTickleManager.removeListener(this);
    }

    private String getEndingTime() {
        PlaybackView playbackView = PlaybackPresenter.instance(getContext()).getView();

        long remainingTimeMs = 0;

        if (playbackView != null && playbackView.getVideo() != null && !playbackView.getVideo().isLive) {
            remainingTimeMs = playbackView.getDurationMs() - playbackView.getPositionMs();
            remainingTimeMs = applySpeedCorrection(remainingTimeMs);
        }

        if (remainingTimeMs == 0) {
            return null;
        }

        return DateHelper.toShortTime(System.currentTimeMillis() + remainingTimeMs);
    }

    private long applySpeedCorrection(long timeMs) {
        timeMs = (long) (timeMs / mPlayerData.getSpeed());

        return timeMs >= 0 ? timeMs : 0;
    }
}
