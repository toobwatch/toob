package watch.toob.tv.ui.browse.video;

import android.os.Bundle;
import androidx.annotation.Nullable;
import watch.toob.common.app.presenters.BrowsePresenter;
import watch.toob.common.app.presenters.interfaces.VideoGroupPresenter;

public class VideoRowsFragment extends MultipleRowsFragment {
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter());
        }
    }

    @Override
    protected VideoGroupPresenter getMainPresenter() {
        return BrowsePresenter.instance(getContext());
    }

    @Override
    public void setExpand(boolean expand) {
        super.setExpand(true);
    }
}
