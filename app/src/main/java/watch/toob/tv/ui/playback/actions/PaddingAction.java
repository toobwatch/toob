package watch.toob.tv.ui.playback.actions;

import androidx.leanback.widget.Action;

public class PaddingAction extends Action {
    private int mPadding;

    public PaddingAction(long id) {
        super(id);
    }

    public int getPadding() {
        return mPadding;
    }

    public void setPadding(int padding) {
        mPadding = padding;
    }
}
