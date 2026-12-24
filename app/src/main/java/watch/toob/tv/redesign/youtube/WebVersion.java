package watch.toob.tv.redesign.youtube;

import watch.toob.youtubeapi.common.helpers.AppClient;

final class WebVersion {
    private WebVersion() {
    }

    static String current() {
        return AppClient.WEB.getClientVersion();
    }
}
