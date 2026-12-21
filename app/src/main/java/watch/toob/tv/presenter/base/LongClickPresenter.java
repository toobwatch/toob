package watch.toob.tv.presenter.base;

import android.view.KeyEvent;
import androidx.leanback.widget.Presenter;
import watch.toob.sharedutils.helpers.KeyHelpers;
import watch.toob.common.prefs.GeneralData;

public abstract class LongClickPresenter extends Presenter {
    private OnItemLongPressedListener mLongPressedListener;
    private Boolean mLongPressDisabled;

    public void setOnItemViewLongPressedListener(OnItemLongPressedListener listener) {
        mLongPressedListener = listener;
    }

    @Override
    public void onBindViewHolder(ViewHolder viewHolder, Object item) {
        if (mLongPressDisabled == null) {
            mLongPressDisabled = GeneralData.instance(viewHolder.view.getContext()).isOkButtonLongPressDisabled();
        }

        viewHolder.view.setOnLongClickListener(v -> {
            if (mLongPressedListener != null && !mLongPressDisabled) {
                mLongPressedListener.onItemLongPressed(viewHolder, item);

                return true;
            }

            return false;
        });

        viewHolder.view.setOnKeyListener((v, keyCode, event) -> {
            if (mLongPressedListener != null) {
                if (KeyHelpers.isMenuKey(keyCode)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        mLongPressedListener.onItemLongPressed(viewHolder, item);
                    }
                }
            }

            return false;
        });
    }

    @Override
    public void onUnbindViewHolder(ViewHolder viewHolder) {
        if (mLongPressedListener != null) {
            viewHolder.view.setOnLongClickListener(null);
        }

        if (mLongPressedListener != null) {
            viewHolder.view.setOnKeyListener(null);
        }
    }
}
