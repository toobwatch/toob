package watch.toob.youtubeapi.search.v1;

import watch.toob.googlecommon.common.helpers.RetrofitOkHttpHelper;
import watch.toob.googlecommon.common.helpers.tests.TestHelpers;
import watch.toob.youtubeapi.search.v1.models.SearchResult;
import watch.toob.youtubeapi.search.v1.models.SearchResultContinuation;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowLog;

import java.util.List;

import static org.junit.Assert.assertTrue;

@Ignore("Search v1 not used")
@RunWith(RobolectricTestRunner.class)
public class SearchServiceSignedTest {
    private SearchService mService;

    @Before
    public void setUp() {
        System.setProperty("javax.net.ssl.trustStoreType", "JKS");

        ShadowLog.stream = System.out;

        mService = new SearchService();

        RetrofitOkHttpHelper.getAuthHeaders().put("Authorization", TestHelpers.getAuthorization());
    }

    @Test
    public void testSearchNotEmpty() {
        SearchResult searchResult = mService.getSearch("any search text");
        assertTrue("search not empty?", searchResult.getItemWrappers().size() != 0);

        SearchResultContinuation nextSearchResult = mService.continueSearch(searchResult.getNextPageKey());
        assertTrue("next search not empty?", nextSearchResult.getItemWrappers().size() != 0);
    }

    @Test
    public void testThatSearchTagsNotEmpty() {
        List<String> searchTags = mService.getSearchTags("");

        assertTrue("search tags not empty?", searchTags != null && !searchTags.isEmpty());
    }
}