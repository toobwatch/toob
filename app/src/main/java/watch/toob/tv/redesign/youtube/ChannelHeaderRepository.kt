package watch.toob.tv.redesign.youtube

import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import watch.toob.common.app.models.local.ChannelFaces
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ChannelHeader(
    val title: String?,
    val handle: String?,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val subscribers: String?,
    val videos: String?,
)

object ChannelHeaderRepository {
    private const val TAG = "ToobChannel"
    private const val URL_BROWSE = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false"
    private val cache = LruCache<String, ChannelHeader>(32)

    suspend fun load(channelId: String): ChannelHeader? {
        val key = "$channelId ${Locale.getDefault()}"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching { fetch(channelId) }
                .onFailure { Log.w(TAG, "header for $channelId failed", it) }
                .getOrNull()
                ?.also {
                    cache.put(key, it)
                    ChannelFaces.learn(channelId, it.title, it.avatarUrl)
                }
        }
    }

    private fun fetch(channelId: String): ChannelHeader? {
        val locale = Locale.getDefault()
        val body = JSONObject()
            .put("context", JSONObject().put("client", JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", WebVersion.current())
                .put("hl", locale.language.ifBlank { "de" })
                .put("gl", locale.country.ifBlank { "DE" })))
            .put("browseId", channelId)
            .toString()
        val connection = (URL(URL_BROWSE).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 8000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode != 200) return null
            val header = JsonReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                var found: JSONObject? = null
                reader.beginObject()
                while (reader.hasNext()) {
                    if (reader.nextName() == "header") {
                        found = readValue(reader) as? JSONObject
                        break
                    } else {
                        reader.skipValue()
                    }
                }
                found
            } ?: return null
            return parse(header)
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(header: JSONObject): ChannelHeader? {
        header.optJSONObject("pageHeaderRenderer")?.optJSONObject("content")?.optJSONObject("pageHeaderViewModel")?.let { vm ->
            val rows = ArrayList<List<String>>()
            vm.path("metadata", "contentMetadataViewModel")?.optJSONArray("metadataRows")?.forEachObject { row ->
                val texts = ArrayList<String>()
                row.optJSONArray("metadataParts")?.forEachObject { part ->
                    part.optJSONObject("text")?.optString("content")?.takeIf { it.isNotBlank() }?.let(texts::add)
                }
                rows.add(texts)
            }
            val parts = rows.flatten()
            val counts = countsOf(rows)
            return ChannelHeader(
                title = vm.path("title", "dynamicTextViewModel", "text")?.optString("content")?.ifBlank { null },
                handle = parts.firstOrNull { it.startsWith("@") },
                avatarUrl = bestImage(vm.path("image", "decoratedAvatarViewModel", "avatar", "avatarViewModel", "image")?.optJSONArray("sources"), 400),
                bannerUrl = bestImage(vm.path("banner", "imageBannerViewModel", "image")?.optJSONArray("sources"), 2200),
                subscribers = counts.first,
                videos = counts.second,
            )
        }
        header.optJSONObject("c4TabbedHeaderRenderer")?.let { h ->
            return ChannelHeader(
                title = h.optString("title").ifBlank { null },
                handle = h.path("channelHandleText")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text"),
                avatarUrl = bestImage(h.optJSONObject("avatar")?.optJSONArray("thumbnails"), 400),
                bannerUrl = bestImage(h.optJSONObject("banner")?.optJSONArray("thumbnails"), 2200),
                subscribers = h.optJSONObject("subscriberCountText")?.optString("simpleText")?.ifBlank { null },
                videos = null,
            )
        }
        return null
    }

    private fun countsOf(rows: List<List<String>>): Pair<String?, String?> {
        val plain = rows.map { row -> row.filterNot { it.startsWith("@") } }
        plain.firstOrNull { row -> row.size >= 2 && hasDigit(row[0]) }?.let { return it[0] to it[1] }
        val parts = plain.flatten()
        val numbers = parts.filter(::hasDigit)
        val videos = parts.firstOrNull { it.contains("Video", true) } ?: numbers.getOrNull(1)
        val subscribers = parts.firstOrNull { it.contains("Abonnent", true) || it.contains("subscriber", true) } ?: numbers.firstOrNull { it != videos }
        return subscribers to videos
    }

    private fun hasDigit(text: String) = text.any { it.isDigit() }

    private fun bestImage(sources: JSONArray?, maxWidth: Int): String? {
        if (sources == null || sources.length() == 0) return null
        var best: JSONObject? = null
        var smallest: JSONObject? = null
        sources.forEachObject { s ->
            val w = s.optInt("width")
            if (w <= maxWidth && (best == null || w > best!!.optInt("width"))) best = s
            if (smallest == null || w < smallest!!.optInt("width")) smallest = s
        }
        val url = (best ?: smallest)?.optString("url")?.ifBlank { null } ?: return null
        return if (url.startsWith("//")) "https:$url" else url
    }

    private fun JSONObject.path(vararg keys: String): JSONObject? {
        var o: JSONObject? = this
        for (k in keys) o = o?.optJSONObject(k)
        return o
    }

    private inline fun JSONArray.forEachObject(block: (JSONObject) -> Unit) {
        for (i in 0 until length()) optJSONObject(i)?.let(block)
    }

    private fun readValue(reader: JsonReader): Any? = when (reader.peek()) {
        JsonToken.BEGIN_OBJECT -> {
            val o = JSONObject()
            reader.beginObject()
            while (reader.hasNext()) o.put(reader.nextName(), readValue(reader))
            reader.endObject()
            o
        }
        JsonToken.BEGIN_ARRAY -> {
            val a = JSONArray()
            reader.beginArray()
            while (reader.hasNext()) a.put(readValue(reader))
            reader.endArray()
            a
        }
        JsonToken.STRING -> reader.nextString()
        JsonToken.NUMBER -> reader.nextString().let { it.toLongOrNull() ?: it.toDoubleOrNull() ?: it }
        JsonToken.BOOLEAN -> reader.nextBoolean()
        JsonToken.NULL -> { reader.nextNull(); JSONObject.NULL }
        else -> { reader.skipValue(); null }
    }
}
