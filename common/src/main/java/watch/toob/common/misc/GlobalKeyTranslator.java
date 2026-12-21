package watch.toob.common.misc;

import android.content.Context;
import android.view.KeyEvent;
import watch.toob.common.app.presenters.PlaybackPresenter;
import watch.toob.common.app.presenters.SearchPresenter;
import watch.toob.common.prefs.GeneralData;

import java.util.Map;

public class GlobalKeyTranslator extends KeyTranslator {
    private final Context mContext;

    public GlobalKeyTranslator(Context context) {
        mContext = context;
    }

    @Override
    protected void initKeyMapping() {
        Map<Integer, Integer> globalKeyMapping = getKeyMapping();

        globalKeyMapping.put(KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK);
        globalKeyMapping.put(KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK);
        globalKeyMapping.put(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER);
        globalKeyMapping.put(KeyEvent.KEYCODE_BUTTON_C, KeyEvent.KEYCODE_DPAD_CENTER);

        if (!getPlaybackPresenter().isInPipMode()) {
            globalKeyMapping.put(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_DPAD_CENTER);
        } else {
            globalKeyMapping.remove(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        }

    }

    @Override
    protected void initActionMapping() {
        addSearchAction();
    }

    private void addSearchAction() {
        Runnable searchAction = () -> getSearchPresenter().startSearch(null);

        Map<Integer, Runnable> actionMapping = getActionMapping();

        actionMapping.put(KeyEvent.KEYCODE_AT, searchAction);

        if (getGeneralData().getChannelUpDownAction() == GeneralData.ACTION_SEARCH) {
            actionMapping.put(KeyEvent.KEYCODE_CHANNEL_UP, searchAction);
            actionMapping.put(KeyEvent.KEYCODE_CHANNEL_DOWN, searchAction);
        }
    }

    private GeneralData getGeneralData() {
        return GeneralData.instance(mContext);
    }

    private PlaybackPresenter getPlaybackPresenter() {
        return PlaybackPresenter.instance(mContext);
    }

    private SearchPresenter getSearchPresenter() {
        return SearchPresenter.instance(mContext);
    }
}
