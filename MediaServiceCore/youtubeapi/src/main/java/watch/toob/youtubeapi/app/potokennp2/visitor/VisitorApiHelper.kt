package watch.toob.youtubeapi.app.potokennp2.visitor

import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.common.helpers.QueryBuilder

internal object VisitorApiHelper {
    fun getVisitorQuery(): String {
        return QueryBuilder(AppClient.WEB)
            .build()
    }
}