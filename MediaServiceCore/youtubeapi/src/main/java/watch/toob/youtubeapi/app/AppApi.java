package watch.toob.youtubeapi.app;

import watch.toob.youtubeapi.app.models.AppInfo;
import watch.toob.youtubeapi.app.models.ClientData;
import watch.toob.youtubeapi.app.models.PlayerData;
import watch.toob.youtubeapi.app.models.TvConfig;
import watch.toob.googlecommon.common.converters.regexp.WithRegExp;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Url;

@WithRegExp
public interface AppApi {
    @GET("https://www.youtube.com/tv")
    Call<AppInfo> getAppInfo(@Header("User-Agent") String userAgent);

    @GET("https://www.youtube.com/tv")
    Call<AppInfo> getAppInfo(@Header("User-Agent") String userAgent, @Header("Cookie") String visitorInfoLive);

    @GET
    Call<PlayerData> getPlayerData(@Url String playerUrl);

    @GET("https://www.youtube.com/tv_config?action_get_config=true&client=lb4&theme=cl")
    Call<TvConfig> getTvConfig();

    @GET
    Call<ClientData> getClientData(@Url String clientUrl);
}
