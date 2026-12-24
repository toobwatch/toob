package watch.toob.ios

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

interface Store {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

object Words {
    private class Pack(val code: String, val own: Map<String, String>, val base: Map<String, String>)

    private var pack by mutableStateOf(Pack("en", emptyMap(), emptyMap()))

    val names = mapOf(
        "az" to "Azərbaycanca", "id" to "Bahasa Indonesia", "ms" to "Bahasa Melayu", "ca" to "Català", "cs" to "Čeština", "da" to "Dansk", "de" to "Deutsch",
        "et" to "Eesti", "en" to "English", "es" to "Español", "fr" to "Français", "gl" to "Galego", "hr" to "Hrvatski", "it" to "Italiano", "lv" to "Latviešu",
        "lt" to "Lietuvių", "hu" to "Magyar", "nl" to "Nederlands", "nb" to "Norsk", "pl" to "Polski", "pt" to "Português", "pt-BR" to "Português (Brasil)",
        "ro" to "Română", "sq" to "Shqip", "sk" to "Slovenčina", "sl" to "Slovenščina", "fi" to "Suomi", "sv" to "Svenska", "vi" to "Tiếng Việt", "tr" to "Türkçe",
        "el" to "Ελληνικά", "be" to "Беларуская", "bg" to "Български", "ru" to "Русский", "sr" to "Српски", "uk" to "Українська", "hy" to "Հայերեն", "ka" to "ქართული",
        "he" to "עברית", "ar" to "العربية", "fa" to "فارسی", "hi" to "हिन्दी", "bn" to "বাংলা", "te" to "తెలుగు", "th" to "ไทย", "ko" to "한국어", "ja" to "日本語",
        "zh" to "简体中文", "zh-TW" to "繁體中文",
    )

    val code: String get() = pack.code

    val decimal: String get() = if (code in setOf("en", "ja", "zh", "zh-TW", "ko", "th", "he", "hi", "ms", "te", "bn", "ar", "fa")) "." else ","

    fun find(tag: String): String? {
        val parts = tag.replace('_', '-').split('-')
        val language = when (parts.first().lowercase()) { "iw" -> "he"; "in" -> "id"; "no", "nn" -> "nb"; "mo" -> "ro"; else -> parts.first().lowercase() }
        if (language == "zh") return if (parts.any { it.uppercase() in setOf("TW", "HK", "MO", "HANT") }) "zh-TW" else "zh"
        if (language == "pt") return if (parts.any { it.uppercase() == "BR" }) "pt-BR" else "pt"
        return language.takeIf { it in names }
    }

    fun load(code: String, english: String, local: String) {
        pack = Pack(code, parse(local), parse(english))
    }

    fun get(key: String): String = pack.own[key] ?: pack.base[key] ?: key

    private fun parse(text: String): Map<String, String> =
        (Json.parseToJsonElement(text) as JsonObject).mapValues { it.value.jsonPrimitive.contentOrNull.orEmpty() }
}

@Stable
internal class LanguageChoice(private val store: Store, tag: String) {
    val system = Words.find(tag) ?: "en"
    var chosen by mutableStateOf(store.get(KEY)?.let(Words::find))
        private set
    val code: String get() = chosen ?: system

    fun choose(code: String?) {
        store.put(KEY, code)
        chosen = code
    }

    private companion object {
        const val KEY = "language"
    }
}

fun tr(key: String, vararg args: Any): String {
    var text = Words.get(key)
    args.forEachIndexed { i, value ->
        text = text.replace("%${i + 1}\$s", value.toString()).replace("%${i + 1}\$d", value.toString())
        if (i == 0) text = text.replace("%s", value.toString())
    }
    return text.replace("%%", "%")
}
