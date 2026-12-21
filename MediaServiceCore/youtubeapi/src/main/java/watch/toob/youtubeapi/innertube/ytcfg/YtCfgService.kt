package watch.toob.youtubeapi.innertube.ytcfg

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.innertube.utils.traverseObj

internal object YtCfgService {
    private val api = RetrofitHelper.create(YtCfgApi::class.java)
    private var cachedEncryptedHostFlags: String? = null
    private var cachedEmbedVisitorData: String? = null

    fun getCachedEncryptedHostFlags(videoId: String?): String? {
        return cachedEncryptedHostFlags ?: getEncryptedHostFlags(videoId)
    }

    @JvmStatic
    fun getCachedEmbedVisitorData(): String? {
        return cachedEmbedVisitorData
    }

    fun getEncryptedHostFlags(videoId: String?): String? {
        if (videoId == null)
            return null

        val ytCfg = downloadYtCfg(AppClient.WEB_EMBED, videoId)

        return traverseObj(
            ytCfg,
            "WEB_PLAYER_CONTEXT_CONFIGS",
            "WEB_PLAYER_CONTEXT_CONFIG_ID_EMBEDDED_PLAYER",
            "encryptedHostFlags"
        )?.asString?.also {
            cachedEmbedVisitorData = traverseObj(ytCfg, "INNERTUBE_CONTEXT", "client", "visitorData")?.asString
            cachedEncryptedHostFlags = it
        }
    }

    private fun downloadYtCfg(client: AppClient, videoId: String?): JsonObject? {
        val configUrl = client.getRefererUrl(videoId) ?: return null
        val wrapper = api.getYtCfg(configUrl, client.userAgent)
        val ytCfgStr = RetrofitHelper.get(wrapper)

        val parser = JsonParser()
        return parser.parse(ytCfgStr?.ytCfg).asJsonObject
    }
}