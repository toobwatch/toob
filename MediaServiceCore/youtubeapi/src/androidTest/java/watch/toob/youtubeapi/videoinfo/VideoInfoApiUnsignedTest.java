package watch.toob.youtubeapi.videoinfo;

import watch.toob.googlecommon.common.helpers.RetrofitOkHttpHelper;
import watch.toob.googlecommon.common.helpers.tests.TestHelpers;
import watch.toob.youtubeapi.common.helpers.AppClient;
import watch.toob.youtubeapi.videoinfo.models.VideoInfo;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

public class VideoInfoApiUnsignedTest extends BaseVideoInfoApiTest {
    @Before
    public void setUp() throws Exception {
        initBase();
        RetrofitOkHttpHelper.setDisableCompression(true);
        RetrofitOkHttpHelper.getAuthHeaders().clear();
    }

    @Ignore("Require sign-in")
    @Test
    public void testThatAgeRestrictedVideoContainsRequiredFields() {
        testThatNonLiveVideoInfoContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_AGE_RESTRICTED));
    }

    @Test
    public void testThatUnavailableVideoContainsRequiredFields() {
        testThatNonLiveVideoInfoContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_UNAVAILABLE));
    }

    @Test
    public void testThatLiveVideoContainsSpecificFields() {
        testThatLiveVideoContainsSpecificFields(getVideoInfo(TestHelpers.VIDEO_ID_LIVE));
    }

    @Test
    public void testThatVideoWithCaptionsContainsRequiredFields() {
        testThatVideoWithCaptionsContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_CAPTIONS));
    }

    @Test
    public void testSabrFormats() {
        VideoInfo videoInfo = getVideoInfo(AppClient.WEB, TestHelpers.VIDEO_ID_MUSIC_2);
        decipherFormats(videoInfo);
        Assert.assertTrue("Sabr format exists", TestHelpers.urlExists(videoInfo.getServerAbrStreamingUrl()));
    }
}