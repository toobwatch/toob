package watch.toob.ios

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

interface Store {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

object Words {
    private var own: Map<String, String> = emptyMap()
    private var base: Map<String, String> = emptyMap()

    val codes = setOf(
        "ar", "az", "be", "bg", "bn", "ca", "cs", "da", "de", "el", "en", "es", "et", "fa", "fi", "fr", "gl", "he", "hi", "hr", "hu", "hy", "id", "it", "ja", "ka",
        "ko", "lt", "lv", "ms", "nb", "nl", "pl", "pt", "pt-BR", "ro", "ru", "sk", "sl", "sq", "sr", "sv", "te", "th", "tr", "uk", "vi", "zh", "zh-TW",
    )

    var code = "en"
        private set

    fun pick(tag: String): String = choose(tag).also { code = it }

    private fun choose(tag: String): String {
        val parts = tag.replace('_', '-').split('-')
        val language = when (parts.first().lowercase()) { "iw" -> "he"; "in" -> "id"; "no", "nn" -> "nb"; "mo" -> "ro"; else -> parts.first().lowercase() }
        if (language == "zh") return if (parts.any { it.uppercase() in setOf("TW", "HK", "MO", "HANT") }) "zh-TW" else "zh"
        if (language == "pt") return if (parts.any { it.uppercase() == "BR" }) "pt-BR" else "pt"
        return if (language in codes) language else "en"
    }

    fun load(english: String, local: String) {
        base = parse(english)
        own = parse(local)
    }

    fun get(key: String): String = own[key] ?: base[key] ?: key

    private fun parse(text: String): Map<String, String> =
        (Json.parseToJsonElement(text) as JsonObject).mapValues { it.value.jsonPrimitive.contentOrNull.orEmpty() }
}

fun tr(key: String, vararg args: Any): String {
    var text = Words.get(key)
    args.forEachIndexed { i, value ->
        text = text.replace("%${i + 1}\$s", value.toString()).replace("%${i + 1}\$d", value.toString())
        if (i == 0) text = text.replace("%s", value.toString())
    }
    return text.replace("%%", "%")
}
