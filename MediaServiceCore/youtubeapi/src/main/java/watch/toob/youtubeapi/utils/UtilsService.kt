package watch.toob.youtubeapi.utils

import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.youtubeapi.common.helpers.PostDataHelper
import watch.toob.youtubeapi.common.models.gen.getBrowseId
import java.util.concurrent.ConcurrentHashMap

object UtilsService {
    private const val CHANNEL_ID_PREFIX = "UC"
    private val mUtilsApi = RetrofitHelper.create(UtilsApi::class.java)
    private val mResolveUrlApi = RetrofitHelper.create(ResolveUrlApi::class.java)
    private val mResolvedIds = ConcurrentHashMap<String, String>()

    @JvmStatic
    fun canonicalChannelId(channelId: String?): String? {
        if (channelId == null || !channelId.startsWith("@")) return channelId

        val key = channelId.lowercase()

        mResolvedIds[key]?.let { return it }

        val resolvedId = runCatching { resolveWithApi(channelId) }.getOrNull() ?: resolveWithPage(channelId)

        if (resolvedId != null) mResolvedIds[key] = resolvedId

        return resolvedId
    }

    private fun resolveWithApi(handle: String): String? {
        val name = handle.filterNot { it == '"' || it == '\\' || it.isISOControl() }
        val query = PostDataHelper.createQueryWeb("\"url\":\"https://www.youtube.com/$name\"")

        return RetrofitHelper.get(mResolveUrlApi.resolveUrl(query), false)?.endpoint?.getBrowseId()?.takeIf { it.startsWith(CHANNEL_ID_PREFIX) }
    }

    private fun resolveWithPage(handle: String): String? {
        return RetrofitHelper.get(mUtilsApi.canonicalChannelId(handle.substring(1)))?.channelId
    }
}