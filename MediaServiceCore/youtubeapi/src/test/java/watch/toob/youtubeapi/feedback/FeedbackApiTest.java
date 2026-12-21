package watch.toob.youtubeapi.feedback;

import watch.toob.googlecommon.common.helpers.RetrofitHelper;
import watch.toob.googlecommon.common.helpers.RetrofitOkHttpHelper;
import watch.toob.googlecommon.common.helpers.tests.TestHelpers;
import watch.toob.youtubeapi.feedback.models.FeedbackResponse;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowLog;
import retrofit2.Call;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class FeedbackApiTest {
    private static final String SAMPLE_TOKEN = "AB9zfpIM9cPZbJlLPimo5tD6dMauYqUvQdwDIKB3mOBOnh1nwz5zztz28BZ75alUCedlk2Tfe6qzogkqvHWGY9rSEQNcMugsEAuapP5WDnszLi5GLCZg2D8uK2bSJbnGocCchc5KKoE2";
    private FeedbackApi mService;

    @Before
    public void setUp() {
        System.setProperty("javax.net.ssl.trustStoreType", "JKS");

        ShadowLog.stream = System.out;

        mService = RetrofitHelper.create(FeedbackApi.class);

        RetrofitOkHttpHelper.getAuthHeaders().put("Authorization", TestHelpers.getAuthorization());
    }

    @Test
    public void testThatFeedbackIsSuccessful() {
        Call<FeedbackResponse> wrapper = mService.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(SAMPLE_TOKEN));

        FeedbackResponse feedbackResponse = RetrofitHelper.get(wrapper);

        assertTrue("Feedback successful", feedbackResponse.isProcessed());
    }

    @Test
    public void testThatReasonsNotEmpty() {
        Call<FeedbackResponse> wrapper = mService.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(SAMPLE_TOKEN));

        FeedbackResponse feedbackResponse = RetrofitHelper.get(wrapper);

        assertNotNull("Has dialog title", feedbackResponse.getTitle());
        assertNotNull("Has reasons", feedbackResponse.getReasons());
    }
}