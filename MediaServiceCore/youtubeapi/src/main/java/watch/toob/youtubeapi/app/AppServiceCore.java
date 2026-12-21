package watch.toob.youtubeapi.app;

import androidx.annotation.Nullable;

import watch.toob.youtubeapi.app.models.AppInfo;
import watch.toob.youtubeapi.app.models.ClientData;
import watch.toob.youtubeapi.app.models.TvConfig;
import watch.toob.youtubeapi.app.playerdata.PlayerDataExtractor;
import watch.toob.youtubeapi.app.playerdata.TclPlayerDataExtractor;
import watch.toob.youtubeapi.app.playerdata.WebPlayerDataExtractor;
import watch.toob.googlecommon.common.helpers.DefaultHeaders;
import watch.toob.googlecommon.common.helpers.RetrofitHelper;
import watch.toob.youtubeapi.common.helpers.AppClient;
import watch.toob.youtubeapi.service.internal.MediaServiceData;

import retrofit2.Call;
import retrofit2.Response;

class AppServiceCore {
    private static final String TAG = AppServiceCore.class.getSimpleName();
    private final AppApi mAppApi;

    public AppServiceCore() {
        mAppApi = RetrofitHelper.create(AppApi.class);
    }

    public AppInfo getAppInfo(String userAgent) {
        String visitorCookie = getData().getVisitorCookie();
        Call<AppInfo> wrapper = mAppApi.getAppInfo(userAgent, visitorCookie);
        AppInfo result = null;

        Response<AppInfo> response = RetrofitHelper.getResponse(wrapper);

        if (response != null) {
            getData().setVisitorCookie(RetrofitHelper.getCookies(response));
            result = response.body();
        }

        return result;
    }

    public PlayerDataExtractor getPlayerDataExtractor() {
        return getPlayerDataExtractor(getPlayerUrl());
    }

    public PlayerDataExtractor getPlayerDataExtractor(String playerUrl) {
        return getPlayerDataExtractor(null, playerUrl);
    }

    public PlayerDataExtractor getPlayerDataExtractor(@Nullable AppClient client) {
        return getPlayerDataExtractor(client, getPlayerUrl());
    }

    public PlayerDataExtractor getPlayerDataExtractor(@Nullable AppClient client, String playerUrl) {
        return isTcl(client) ? new TclPlayerDataExtractor(playerUrl) : new WebPlayerDataExtractor(playerUrl);
    }

    public TvConfig getTvConfig() {
        Call<TvConfig> wrapper = mAppApi.getTvConfig();
        return RetrofitHelper.get(wrapper);
    }

    protected boolean isTcl(@Nullable AppClient client) {
        return client != null && client.isTVClient() && client != AppClient.TV_DOWNGRADED;
    }

    protected ClientData getClientData(String clientUrl) {
        if (clientUrl == null) {
            return null;
        }

        Call<ClientData> wrapper = mAppApi.getClientData(clientUrl);
        ClientData clientData = RetrofitHelper.get(wrapper);

        if (clientData == null) {
            clientData = RetrofitHelper.get(mAppApi.getClientData(getLegacyClientUrl(clientUrl)));
        }

        return clientData;
    }
    
    private static String getLegacyClientUrl(String clientUrl) {
        if (clientUrl == null) {
            return null;
        }

        return clientUrl
                .replace("/dg=0/", "/exm=base/ed=1/")
                .replace("/m=base", "/m=main");
    }

    public void invalidateVisitorData() {
        getData().setVisitorCookie(null);
    }

    public void invalidateCache() {
    }

    public boolean isPlayerCacheActual() {
        return false;
    }

    public String getClientId() {
        ClientData clientData = getClientData();
        return clientData != null ? clientData.getClientId() : null;
    }

    public String getClientSecret() {
        ClientData clientData = getClientData();
        return clientData != null ? clientData.getClientSecret() : null;
    }

    public String getVisitorData() {
        AppInfo appInfoData = getAppInfoData();
        return appInfoData != null ? appInfoData.getVisitorData() : null;
    }

    public String getPlayerUrl() {
        AppInfo appInfoData = getAppInfoData();
        return appInfoData != null ? appInfoData.getPlayerUrl() : null;
    }

    public String getClientUrl() {
        AppInfo appInfoData = getAppInfoData();
        return appInfoData != null ? appInfoData.getClientUrl() : null;
    }

    private AppInfo getAppInfoData() {
        return getAppInfo(DefaultHeaders.APP_USER_AGENT);
    }

    private ClientData getClientData() {
        return getClientData(getClientUrl());
    }

    public void warmUpCacheIfNeeded(@Nullable AppClient client) {
        getAppInfoData();
        getClientData();
        getPlayerDataExtractor(client);
    }

    protected MediaServiceData getData() {
        return MediaServiceData.instance();
    }
}
