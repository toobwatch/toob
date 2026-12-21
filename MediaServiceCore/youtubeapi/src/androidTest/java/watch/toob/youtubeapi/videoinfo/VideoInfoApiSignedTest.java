package watch.toob.youtubeapi.videoinfo;

import static org.junit.Assert.assertTrue;

import watch.toob.googlecommon.common.helpers.RetrofitOkHttpHelper;
import watch.toob.googlecommon.common.helpers.tests.TestHelpers;
import watch.toob.youtubeapi.common.helpers.AppClient;
import watch.toob.youtubeapi.innertube.initialresponse.InitialResponseService;
import watch.toob.youtubeapi.videoinfo.models.VideoInfo;

import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class VideoInfoApiSignedTest extends BaseVideoInfoApiTest {
    @Before
    public void setUp() {
        initBase();
        RetrofitOkHttpHelper.setDisableCompression(true);
        RetrofitOkHttpHelper.getAuthHeaders().put("Authorization", TestHelpers.getAuthorization());
        RetrofitOkHttpHelper.getAuthHeaders().put("X-Goog-Pageid", TestHelpers.getPageIdToken());
    }

    @Test
    public void testThatAgeRestrictedVideoContainsRequiredFields() {
        testThatNonLiveVideoInfoContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_AGE_RESTRICTED));
    }

    @Test
    public void testThatUnavailableVideoContainsRequiredFields() {
        testThatNonLiveVideoInfoContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_UNAVAILABLE));
    }

    @Test
    public void testThatLiveVideoContainsSpecificFields()  {
        testThatLiveVideoContainsSpecificFields(getVideoInfo(TestHelpers.VIDEO_ID_LIVE));
    }

    @Test
    public void testThatVideoWithCaptionsContainsRequiredFields() {
        testThatVideoWithCaptionsContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_CAPTIONS));
    }

    @Ignore("Protected by CAPTCHA")
    @Test
    public void initialResponseTest() {
        testThatVideoInfoContainsRequiredFields(InitialResponseService.getVideoInfo(TestHelpers.VIDEO_ID_MUSIC_2, true));
    }

    @Test
    public void testThatClientsHaveNonEmptyResponses() {
        List<String> workingClients = new ArrayList<>();
        for (AppClient client : AppClient.values()) {

            VideoInfo result = getVideoInfo(client, TestHelpers.VIDEO_ID_CARTOON);
            if (result != null && !result.isUnplayable()) {
                testThatVideoInfoContainsRequiredFields(result);
                workingClients.add(client.name());
            }
        }

        assertTrue("Has at least 3 working clients", workingClients.size() >= 3);
    }
}