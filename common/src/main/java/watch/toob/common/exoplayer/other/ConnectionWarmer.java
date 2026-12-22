package watch.toob.common.exoplayer.other;

import android.content.Context;
import android.net.Uri;

import watch.toob.common.prefs.PlayerTweaksData;
import watch.toob.sharedutils.cronet.CronetManager;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.okhttp.OkHttpManager;

import org.chromium.net.CronetEngine;
import org.chromium.net.CronetException;
import org.chromium.net.UrlRequest;
import org.chromium.net.UrlResponseInfo;

import java.nio.ByteBuffer;

import okhttp3.Request;
import okhttp3.Response;

public final class ConnectionWarmer {
    private static final String TAG = ConnectionWarmer.class.getSimpleName();
    private static final String MEDIA_HOST_SUFFIX = ".googlevideo.com";

    private ConnectionWarmer() {
    }

    public static void prepare(Context context) {
        warmUp(context, "https://redirector" + MEDIA_HOST_SUFFIX);
    }

    public static void warmUp(Context context, String mediaUrl) {
        String host = mediaUrl != null ? Uri.parse(mediaUrl).getHost() : null;

        if (context == null || host == null || !host.endsWith(MEDIA_HOST_SUFFIX)) {
            return;
        }

        String url = "https://" + host + "/generate_204";
        int source = PlayerTweaksData.instance(context).getPlayerDataSource();

        try {
            if (source == PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET) {
                warmUpCronet(CronetManager.getEngine(context), url);
            } else if (source == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
                warmUpOkHttp(url);
            }
        } catch (Exception e) {
            Log.e(TAG, "Can't warm up the connection: %s", e.getMessage());
        }
    }

    private static void warmUpCronet(CronetEngine engine, String url) {
        if (engine != null) {
            engine.newUrlRequestBuilder(url, new SilentCallback(), Runnable::run).allowDirectExecutor().build().start();
        }
    }

    private static void warmUpOkHttp(String url) throws Exception {
        try (Response ignored = OkHttpManager.instance().getClient().newCall(new Request.Builder().url(url).build()).execute()) {
            Log.d(TAG, "Connection is ready");
        }
    }

    private static final class SilentCallback extends UrlRequest.Callback {
        @Override
        public void onRedirectReceived(UrlRequest request, UrlResponseInfo info, String newLocationUrl) {
            request.cancel();
        }

        @Override
        public void onResponseStarted(UrlRequest request, UrlResponseInfo info) {
            Log.d(TAG, "Connection is ready");
            request.cancel();
        }

        @Override
        public void onReadCompleted(UrlRequest request, UrlResponseInfo info, ByteBuffer byteBuffer) {
            request.cancel();
        }

        @Override
        public void onSucceeded(UrlRequest request, UrlResponseInfo info) {
        }

        @Override
        public void onFailed(UrlRequest request, UrlResponseInfo info, CronetException error) {
            Log.e(TAG, "Can't warm up the connection: %s", error.getMessage());
        }
    }
}
