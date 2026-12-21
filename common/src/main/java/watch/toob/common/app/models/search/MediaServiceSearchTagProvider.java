package watch.toob.common.app.models.search;

import android.text.TextUtils;

import watch.toob.mediaserviceinterfaces.ContentService;
import watch.toob.mediaserviceinterfaces.ServiceManager;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.app.models.search.vineyard.Tag;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.youtubeapi.service.YouTubeServiceManager;
import io.reactivex.disposables.Disposable;

public class MediaServiceSearchTagProvider implements SearchTagsProvider {
    private static final String TAG = MediaServiceSearchTagProvider.class.getSimpleName();
    private final ContentService mContentService;
    private final boolean mIgnoreEmptyQuery;
    private Disposable mTagsAction;

    public MediaServiceSearchTagProvider(boolean ignoreEmptyQuery) {
        mIgnoreEmptyQuery = ignoreEmptyQuery;
        ServiceManager service = YouTubeServiceManager.instance();
        mContentService = service.getContentService();
    }

    @Override
    public void search(String query, ResultsCallback callback) {
        RxHelper.disposeActions(mTagsAction);

        if (mIgnoreEmptyQuery && TextUtils.isEmpty(query)) {
            callback.onResults(null);
            return;
        }

        mTagsAction = mContentService.getSearchTagsObserve(query)
                .subscribe(
                        tags -> callback.onResults(Tag.from(tags)),
                        error -> Log.e(TAG, "Result is empty. Just ignore it. Error msg: %s", error.getMessage())
                );
    }
}
