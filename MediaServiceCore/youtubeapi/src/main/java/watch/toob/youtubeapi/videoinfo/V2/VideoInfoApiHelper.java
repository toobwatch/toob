package watch.toob.youtubeapi.videoinfo.V2;

import watch.toob.youtubeapi.app.PoTokenGate;
import watch.toob.youtubeapi.app.ReloadPlaybackGate;
import watch.toob.youtubeapi.common.helpers.AppClient;
import watch.toob.youtubeapi.common.helpers.QueryBuilder;

public class VideoInfoApiHelper {
    public static String getVideoInfoQuery(AppClient client, String videoId, String clickTrackingParams) {
        return createCheckedQuery(client, videoId, clickTrackingParams, client == AppClient.GEO);
    }

    private static String createCheckedQuery(AppClient client, String videoId, String clickTrackingParams, boolean enableGeoFix) {
        return new QueryBuilder(client)
                .setVideoId(videoId)
                .setClickTrackingParams(clickTrackingParams)
                .setPoToken(PoTokenGate.getPoToken(client, videoId))
                .setLivingRoomPoTokenId(PoTokenGate.getLivingRoomPoTokenId(client))
                .setVisitorData(PoTokenGate.getVisitorData(client))
                .setReloadPlaybackToken(ReloadPlaybackGate.getToken(videoId))
                .enableGeoFix(enableGeoFix)
                .build();
    }
}
