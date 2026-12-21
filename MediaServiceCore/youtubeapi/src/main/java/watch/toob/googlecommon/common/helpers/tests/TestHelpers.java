package watch.toob.googlecommon.common.helpers.tests;

import watch.toob.googlecommon.common.models.auth.AccessToken;
import watch.toob.sharedutils.okhttp.OkHttpManager;
import watch.toob.youtubeapi.auth.V2.AuthService;

import okhttp3.Response;

public class TestHelpers extends TestHelpersBase {
    private static String mAuthorization;

    public static String getPageIdToken() {
        return "102307470137119736718";
    }

    public static String getAuthorization() {
        if (mAuthorization != null) {
            return mAuthorization;
        }

        AccessToken token = AuthService.instance().updateAccessTokenRaw(ApiKeys.RAW_JSON_AUTH_DATA_V2);

        if (token == null) {
            throw new IllegalStateException("Token is null");
        }

        if (token.getAccessToken() == null) {
            throw new IllegalStateException("Authorization is null");
        }

        mAuthorization = String.format("%s %s", token.getTokenType(), token.getAccessToken());

        return mAuthorization;
    }

    public static boolean urlExists(String url) {
        Response response = OkHttpManager.instance(false).doHeadRequest(url);
        return response != null && response.isSuccessful();
    }
}
