package watch.toob.youtubeapi.videoinfo.models;

import watch.toob.youtubeapi.service.internal.MediaServiceData;
import watch.toob.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat;

import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowLog;

import java.lang.reflect.Field;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class VideoInfoSabrOnlyTest {
    @Before
    public void setUp() {
        MediaServiceData.instance().setSabrLiveEnabled(true);
    }

    @AfterClass
    public static void afterClass() {
        MediaServiceData.instance().setSabrLiveEnabled(false);
    }

    @Test
    public void aLiveStreamsSabrFormatsArePlayable() throws Exception {
        VideoInfo info = info(true, true, sabrFormat(null));

        assertFalse(info.isUnplayable());
        assertTrue(info.containsAdaptiveVideoInfo());
    }

    @Test
    public void aFinishedStreamsSabrFormatsArePlayable() throws Exception {
        VideoInfo info = info(false, true, sabrFormat("221-7064"));

        assertFalse(info.isUnplayable());
        assertTrue(info.containsAdaptiveVideoInfo());
    }

    @Test
    public void aStreamThatJustEndedIsLeftToAnotherClient() throws Exception {
        VideoInfo info = info(false, true, sabrFormat(null));

        assertTrue(info.isUnplayable());
        assertFalse(info.containsAdaptiveVideoInfo());
    }

    @Test
    public void aStreamThatJustEndedSaysWhyItsUnplayable() throws Exception {
        assertEquals(VideoInfo.UNPLAYABLE_POST_LIVE_SABR_ONLY, info(false, true, sabrFormat(null)).getUnplayableCause());
        assertNull(info(false, true, sabrFormat("221-7064")).getUnplayableCause());
        assertNull(info(true, true, sabrFormat(null)).getUnplayableCause());
    }

    @Test
    public void aVideoWithoutIndexRangeIsntTakenForAStream() throws Exception {
        assertFalse(info(false, false, sabrFormat(null)).isUnplayable());
    }

    @Test
    public void formatsWithUrlsArePlayable() throws Exception {
        AdaptiveVideoFormat format = sabrFormat(null);
        set(format, "mUrl", "https://rr1---sn-test.googlevideo.com/videoplayback?itag=140&source=yt_live_broadcast");

        assertFalse(info(false, true, format).isUnplayable());
    }

    @Test
    public void aRefusedFormatUrlLeavesTheSabrUrl() throws Exception {
        AdaptiveVideoFormat format = sabrFormat(null);
        set(format, "mUrl", "https://rr1---sn-test.googlevideo.com/videoplayback?itag=140&source=yt_live_broadcast&live=1");
        VideoInfo info = info(true, true, format);
        assertFalse(format.isBroken());

        format.clearUrl();

        assertTrue(format.isBroken());
        assertNull(format.getUrl());
        assertFalse(info.isUnplayable());
        assertTrue(info.containsAdaptiveVideoInfo());
    }

    private static VideoInfo info(boolean isLive, boolean isLiveContent, AdaptiveVideoFormat format) throws Exception {
        VideoDetails details = new VideoDetails();
        set(details, "mIsLive", isLive);
        set(details, "mIsLiveContent", isLiveContent);
        VideoInfo info = new VideoInfo();
        set(info, "mVideoDetails", details);
        set(info, "mAdaptiveFormats", Collections.singletonList(format));

        return info;
    }

    private static AdaptiveVideoFormat sabrFormat(String index) throws Exception {
        AdaptiveVideoFormat format = new AdaptiveVideoFormat();
        set(format, "mMimeType", "video/webm; codecs=\"vp9\"");
        if (index != null) {
            set(format, "mIndex", index);
        }

        return format;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Class<?> type = target.getClass();

        while (true) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();

                if (type == null) {
                    throw e;
                }
            }
        }
    }
}
