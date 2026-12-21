package watch.toob.tv.presenter;

import android.content.Context;
import android.util.Pair;
import watch.toob.common.prefs.MainUIData;
import watch.toob.tv.R;
import watch.toob.tv.ui.browse.video.GridFragmentHelper;

public class ShortsCardPresenter extends VideoCardPresenter {
    @Override
    protected Pair<Integer, Integer> getCardDimensPx(Context context) {
        return GridFragmentHelper.getCardDimensPx(context, R.dimen.shorts_card_width, R.dimen.shorts_card_height, MainUIData.instance(context).getVideoGridScale());
    }
}
