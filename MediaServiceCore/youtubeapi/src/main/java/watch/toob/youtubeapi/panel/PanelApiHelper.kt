package watch.toob.youtubeapi.panel

import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.common.helpers.QueryBuilder

internal object PanelApiHelper {
    fun getPanelQuery(panelId: String, params: String): String {
        return QueryBuilder(AppClient.TV)
            .setPanelId(panelId)
            .setParams(params)
            .build()
    }
}