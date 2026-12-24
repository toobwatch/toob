package watch.toob.common.app.models.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class ChannelFace(val title: String, val imageUrl: String)

object ChannelFaces {
    private const val LIMIT = 300
    private val faces = MutableStateFlow<Map<String, ChannelFace>>(emptyMap())

    val known: StateFlow<Map<String, ChannelFace>> = faces

    @JvmStatic
    fun learn(channelId: String?, title: String?, imageUrl: String?) {
        if (channelId == null || !channelId.startsWith("UC") || imageUrl.isNullOrBlank()) return
        val name = title?.trim().orEmpty()
        faces.update { old ->
            val before = old[channelId]
            if (before != null && (before.title.isNotEmpty() || name.isEmpty())) return@update old
            val next = LinkedHashMap(old)
            next[channelId] = ChannelFace(name, before?.imageUrl ?: imageUrl)
            if (next.size > LIMIT) next.remove(next.keys.first())
            next
        }
    }
}
