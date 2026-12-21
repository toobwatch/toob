package watch.toob.common.exoplayer.other;

import androidx.annotation.Nullable;

import com.google.android.exoplayer2.source.sabr.SabrLiveHeadProtocol;
import com.google.android.exoplayer2.source.sabr.parser.misc.Utils;
import watch.toob.googlecommon.common.helpers.DefaultHeaders;
import watch.toob.mediaserviceinterfaces.data.MediaItemFormatInfo;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.okhttp.OkHttpManager;
import watch.toob.youtubeapi.videoinfo.SabrLiveHead;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class SabrLiveHeadFetcher implements SabrLiveHead.Source {
    private static final String TAG = SabrLiveHeadFetcher.class.getSimpleName();
    private static final MediaType PROTOBUF = MediaType.parse("application/x-protobuf");
    private static final int MAX_REDIRECTS = 2;
    private static final long TIMEOUT_MS = 5_000;

    public static void install() {
        SabrLiveHead.setSource(new SabrLiveHeadFetcher());
    }

    @Nullable
    @Override
    public SabrLiveHead fetch(String serverAbrStreamingUrl, String videoPlaybackUstreamerConfig, @Nullable String poToken,
                              MediaItemFormatInfo.ClientInfo clientInfo, SabrLiveHead.Format audio,
                              @Nullable SabrLiveHead.Format video) throws IOException {
        byte[] body = SabrLiveHeadProtocol.createRequestBody(videoPlaybackUstreamerConfig, poToken, clientInfo, audio, video);
        OkHttpClient client = OkHttpManager.instance().getClient().newBuilder()
                .callTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .build();
        String url = serverAbrStreamingUrl;

        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            Request request = new Request.Builder()
                    .url(Utils.updateQuery(url, "rn", 0))
                    .header("User-Agent", DefaultHeaders.APP_USER_AGENT)
                    .header("Accept", "application/vnd.yt-ump")
                    .post(RequestBody.create(PROTOBUF, body))
                    .build();

            try (Response response = client.newCall(request).execute()) {
                ResponseBody responseBody = response.body();

                if (!response.isSuccessful() || responseBody == null) {
                    Log.e(TAG, "Response %s", response.code());
                    return null;
                }

                SabrLiveHeadProtocol.Result result = SabrLiveHeadProtocol.readResponse(responseBody.byteStream());

                if (result.head != null || result.redirectUrl == null) {
                    return result.head;
                }

                url = result.redirectUrl;
            }
        }

        return null;
    }
}
