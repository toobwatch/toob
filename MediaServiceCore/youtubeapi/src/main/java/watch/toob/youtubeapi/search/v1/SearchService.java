package watch.toob.youtubeapi.search.v1;

import androidx.annotation.NonNull;

import watch.toob.sharedutils.mylogger.Log;
import watch.toob.youtubeapi.app.AppService;
import watch.toob.youtubeapi.browse.v1.BrowseService;
import watch.toob.googlecommon.common.helpers.RetrofitHelper;
import watch.toob.googlecommon.common.locale.LocaleManager;
import watch.toob.youtubeapi.search.SearchApiHelper;
import watch.toob.youtubeapi.search.v1.models.SearchResult;
import watch.toob.youtubeapi.search.v1.models.SearchResultContinuation;
import watch.toob.youtubeapi.search.v1.models.SearchTags;
import retrofit2.Call;

import java.util.List;

public class SearchService {
    private static final String TAG = SearchService.class.getSimpleName();
    private final SearchApi mSearchApi;

    public SearchService() {
        mSearchApi = RetrofitHelper.create(SearchApi.class);
    }

    public SearchResult getSearch(String searchText) {
        return getSearch(searchText, -1);
    }

    public SearchResult getSearch(String searchText, int options) {
        Call<SearchResult> wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(searchText, options), getAppService().getVisitorData());
        SearchResult searchResult = RetrofitHelper.get(wrapper);

        if (searchResult == null) {
            Log.e(TAG, "Empty search result for text %s", searchText);
        }

        return searchResult;
    }

    public SearchResultContinuation continueSearch(String nextSearchPageKey) {
        if (nextSearchPageKey == null) {
            Log.e(TAG, "Can't get next search page. Next search key is empty.");
            return null;
        }

        Call<SearchResultContinuation> wrapper = mSearchApi.continueSearchResult(SearchApiHelper.getContinuationQuery(nextSearchPageKey));
        SearchResultContinuation searchResult = RetrofitHelper.get(wrapper);

        if (searchResult == null) {
            Log.e(TAG, "Empty next search page result for key %s", nextSearchPageKey);
        }

        return searchResult;
    }

    public List<String> getSearchTags(String searchText) {
        String country = null;
        String language = null;

        LocaleManager localeManager = LocaleManager.instance();
        country = localeManager.getCountry();

        return getSearchTags(searchText, null, country, language);
    }

    private List<String> getSearchTags(String searchText, String suggestToken, String country, String language) {
        if (searchText == null) {
            searchText = "";
        }

        Call<SearchTags> wrapper =
                mSearchApi.getSearchTags(
                        searchText,
                        suggestToken,
                        country,
                        language
                );
        SearchTags searchTags = RetrofitHelper.get(wrapper);

        if (searchTags != null && searchTags.getSearchTags() != null) {
            return searchTags.getSearchTags();
        }

        return null;
    }

    public void clearSearchHistory() {
    }

    public void removeTag(String tag) {
    }

    @NonNull
    private static AppService getAppService() {
        return AppService.instance();
    }

    @NonNull
    private static BrowseService getBrowseService() {
        return BrowseService.instance();
    }
}
