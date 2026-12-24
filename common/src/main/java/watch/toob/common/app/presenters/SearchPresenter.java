package watch.toob.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.search.MediaServiceSearchTagProvider;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.app.presenters.dialogs.VideoActionPresenter;
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import watch.toob.common.app.presenters.interfaces.VideoGroupPresenter;
import watch.toob.common.app.views.SearchView;
import watch.toob.common.misc.ChildMode;
import watch.toob.common.misc.MediaServiceManager;
import watch.toob.common.prefs.AccountsData;

public class SearchPresenter extends BasePresenter<SearchView> implements VideoGroupPresenter {
    @SuppressLint("StaticFieldLeak")
    private static SearchPresenter sInstance;
    private String mSearchText;
    private boolean mIsVoice;
    private boolean mStartPlay;

    private SearchPresenter(Context context) {
        super(context);
    }

    public static SearchPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new SearchPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();

        if (!AccountsData.instance(getContext()).isPasswordAccepted() || getGeneralData().isChildModeEnabled()) {
            getView().finishReally();
            return;
        }

        getView().setTagsProvider(new MediaServiceSearchTagProvider(getSearchData().isSearchHistoryDisabled()));

        startSearchInt();
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        disposeActions();
    }

    @Override
    public void onFinish() {
        super.onFinish();

        mSearchText = null;
        mIsVoice = false;
    }

    @Override
    public void onVideoItemSelected(Video item) {
    }

    @Override
    public void onVideoItemClicked(Video item) {
        if (getView() == null) {
            return;
        }

        VideoActionPresenter.instance(getContext()).apply(item);
    }

    @Override
    public void onVideoItemLongClicked(Video item) {
        if (getView() == null) {
            return;
        }

        VideoMenuPresenter.instance(getContext()).showMenu(item);
    }

    @Override
    public boolean hasPendingActions() {
        return false;
    }

    @Override
    public void onScrollEnd(Video item) {
    }

    public void startVoice() {
        startSearch(null, true, false);
    }

    public void startSearch(String searchText) {
        startSearch(searchText, false, false);
    }

    public void startPlay(String searchText) {
        startSearch(searchText, false, true);
    }

    public boolean takeStartPlay() {
        boolean startPlay = mStartPlay;
        mStartPlay = false;
        return startPlay;
    }

    public String takeSearchText() {
        String searchText = mSearchText;
        mSearchText = null;
        return searchText != null ? searchText.trim() : "";
    }

    public boolean takeVoice() {
        boolean isVoice = mIsVoice;
        mIsVoice = false;
        return isVoice;
    }

    private void startSearch(String searchText, boolean isVoice, boolean startPlay) {
        if (ChildMode.denyView(getContext(), SearchView.class)) {
            return;
        }

        mSearchText = searchText;
        mIsVoice = isVoice;
        mStartPlay = startPlay;

        getViewManager().startView(SearchView.class);
        startSearchInt();
    }

    private void startSearchInt() {
        if (getView() == null) {
            return;
        }

        if ((mIsVoice || getSearchData().isInstantVoiceSearchEnabled()) && mSearchText == null) {
            mIsVoice = false;
            getView().startVoiceRecognition();
        } else {
            getView().startSearch(mSearchText);
        }
    }

    public void disposeActions() {
        if (getView() != null) {
            getView().showProgressBar(false);
        }
        if (getSearchData().isSearchHistoryDisabled()) {
            MediaServiceManager.instance().clearSearchHistory();
        }
    }

    public void forceFinish() {
        if (getView() != null) {
            getView().finishReally();
        }
    }
}
