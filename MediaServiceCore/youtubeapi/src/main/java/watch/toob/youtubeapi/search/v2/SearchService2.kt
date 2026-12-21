package watch.toob.youtubeapi.search.v2

import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.googlecommon.common.locale.LocaleManager
import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.sharedutils.mylogger.Log
import watch.toob.youtubeapi.app.AppService
import watch.toob.youtubeapi.common.models.impl.mediagroup.SearchContinuationMediaGroup
import watch.toob.youtubeapi.common.models.impl.mediagroup.SearchSectionMediaGroup
import watch.toob.youtubeapi.next.v2.gen.WatchNextResultContinuation
import watch.toob.youtubeapi.search.SearchApiHelper
import watch.toob.youtubeapi.search.v2.gen.SearchResult
import watch.toob.youtubeapi.search.v2.gen.SearchTags
import watch.toob.youtubeapi.search.v2.gen.getSections
import retrofit2.Call

private val TAG = SearchService2::class.simpleName

internal open class SearchService2 {
    private val mSearchApi: SearchApi = RetrofitHelper.create(SearchApi::class.java)
    private val mSearchApi2: SearchApi2 = RetrofitHelper.create(SearchApi2::class.java)
    private val mAppService = AppService.instance()

    open fun getSearch(searchText: String?): List<MediaGroup>? {
        return getSearch(searchText, -1)
    }

    open fun getSearch(searchText: String?, options: Int): List<MediaGroup>? {
        val wrapper: Call<SearchResult?> =
            mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(searchText, options), mAppService.visitorData)
        val searchResult = RetrofitHelper.get(wrapper) ?: RetrofitHelper.get(wrapper.clone(), false)

        if (searchResult == null) {
            Log.e(TAG, "Empty search result for text %s", searchText)
        }

        return searchResult?.getSections()?.mapNotNull { it?.let { SearchSectionMediaGroup(it) } }
    }

    fun continueSearch(nextSearchPageKey: String?): MediaGroup? {
        if (nextSearchPageKey == null) {
            Log.e(TAG, "Can't get next search page. Next search key is empty.")
            return null
        }

        val wrapper: Call<WatchNextResultContinuation?>? =
            mSearchApi.continueSearchResult(SearchApiHelper.getContinuationQuery(nextSearchPageKey))
        val searchResult = RetrofitHelper.get(wrapper)

        if (searchResult == null) {
            Log.e(TAG, "Empty next search page result for key %s", nextSearchPageKey)
        }

        return searchResult?.let { SearchContinuationMediaGroup(it) }
    }

    open fun getSearchTags(searchText: String?): List<String>? {
        var country: String? = null
        val language: String? = null

        val localeManager = LocaleManager.instance()
        country = localeManager.country

        return getSearchTags(searchText, null, country, language)
    }

    private fun getSearchTags(searchText: String?, suggestToken: String?, country: String?, language: String?): List<String>? {
        var searchText = searchText
        if (searchText == null) {
            searchText = ""
        }

        val wrapper: Call<SearchTags?>? =
            mSearchApi2.getSearchTags(
                searchText,
                suggestToken,
                country,
                language
            )
        val searchTags = RetrofitHelper.get<SearchTags?>(wrapper)

        if (searchTags != null && searchTags.searchTags != null) {
            return searchTags.searchTags
        }

        return null
    }

    open fun clearSearchHistory() {
    }

    open fun removeTag(tag: String?) {
    }
}