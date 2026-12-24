package watch.toob.ios

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class Features(val shorts: Boolean = true, val comments: Boolean = true, val support: Boolean = true, val feedback: Boolean = true)

internal val LocalFeatures = staticCompositionLocalOf { Features() }

class RemoteMessage(val id: String, val title: String, val text: String, val level: String, val modal: Boolean)

class Remote(private val http: HttpClient, private val store: Store, private val app: String, private val isTest: Boolean = false) {
    private var language = "en"

    private var config: JsonElement? = store.get("config")?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() }
    var version by mutableIntStateOf(0)
        private set

    fun speak(code: String) {
        language = when (code) { "he" -> "iw"; "id" -> "in"; else -> code }
        version++
    }

    suspend fun refresh() {
        val day = now() / 86_400_000
        runCatching {
            val text = http.get("$BASE/v1/config").bodyAsText()
            val fresh = Json.parseToJsonElement(text)
            if (fresh.obj("flags") != null) {
                config = fresh
                store.put("config", text)
                version++
            }
        }
        val last = store.get("day")?.toLongOrNull()
        if (isTest || last == day || store.get("stats") == "off" || !isEnabled("stats")) return
        runCatching {
            val answer = http.post("$BASE/v1/checkin") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("v", app)
                    put("d", "ios")
                    put("l", language)
                    if (last == null) put("g", JsonNull) else put("g", (day - last).coerceIn(1, 31))
                    put("s", 1)
                }.toString())
            }
            if (answer.status.value == 200) store.put("day", day.toString())
        }
    }

    fun features() = Features(isEnabled("shorts"), isEnabled("comments"), isEnabled("support"), isEnabled("feedback"))

    fun isEnabled(key: String): Boolean {
        val flag = config.obj("flags").list().firstOrNull { it.obj("k").str() == key } ?: return true
        val devices = flag.obj("d").list().mapNotNull { it.str() }
        val countries = flag.obj("c").list().mapNotNull { it.str() }
        val targeted = matches(flag.obj("v").str()) && (devices.isEmpty() || "ios" in devices) && (countries.isEmpty() || config.obj("country").str().orEmpty() in countries)
        return if (targeted) flag.obj("on").str() != "false" && bucket() < (flag.obj("pct").str()?.toIntOrNull() ?: 100) else true
    }

    private fun bucket(): Int = store.get("bucket")?.toIntOrNull() ?: (0..99).random().also { store.put("bucket", it.toString()) }

    fun blocked(): String? {
        config.at("locks", app).str()?.takeIf { it.isNotBlank() }?.let { return it }
        val min = config.at("vals", "min_version").str().orEmpty()
        return if (min.isNotBlank() && code(app) < code(min)) "" else null
    }

    fun nextMessage(): RemoteMessage? {
        val seen = store.get("seen").orEmpty().split(',')
        val time = now()
        return config.obj("notes").list().firstNotNullOfOrNull { note ->
            val id = note.obj("id").str() ?: return@firstNotNullOfOrNull null
            val lang = note.obj("lang").str() ?: "*"
            val devices = note.obj("dev").list().mapNotNull { it.str() }
            val until = note.obj("bis").str()?.toLongOrNull() ?: Long.MAX_VALUE
            val level = note.obj("imp").str() ?: "info"
            if (id in seen || lang != "*" && lang != language || devices.isNotEmpty() && "ios" !in devices || !matches(note.obj("vers").str()) ||
                (note.obj("von").str()?.toLongOrNull() ?: 0L) > time || until < time
            ) null
            else RemoteMessage(id, note.obj("t").str().orEmpty(), note.obj("x").str().orEmpty(), level, note.obj("mode").str() == "modal" || level == "crit")
        }
    }

    fun markSeen(message: RemoteMessage) {
        store.put("seen", (store.get("seen").orEmpty().split(',') + message.id).filter { it.isNotBlank() }.takeLast(100).joinToString(","))
    }

    private fun code(version: String): Int {
        val parts = version.split('.').map { it.toIntOrNull() ?: 0 }
        return parts.getOrElse(0) { 0 } * 10000 + parts.getOrElse(1) { 0 } * 100 + parts.getOrElse(2) { 0 }
    }

    private fun matches(range: String?): Boolean {
        val target = range?.substringAfter(' ', "").orEmpty()
        if (target.isEmpty()) return true
        val own = code(app)
        return when (range?.substringBefore(' ')) { "ab" -> own >= code(target); "bis" -> own <= code(target); "nur" -> own == code(target); else -> true }
    }

    private companion object {
        const val BASE = "https://api.toob.watch"
    }
}
