package watch.toob.common.exoplayer.selector

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import java.util.Locale

class AudioLanguageLearner private constructor(context: Context) {
    fun interface Listener {
        fun onAutoDub(videoId: String, dubLanguage: String, originalLanguage: String)
    }

    private class Entry(val videoId: String, val choice: String, val weight: Int)

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())

    private var videoId: String? = null
    private var original: String? = null
    private var originalLabel: String? = null
    private var chosen: String? = null
    private var manual: String? = null
    private var confirmed = false
    private var notified = false

    @Volatile
    var listener: Listener? = null

    @Synchronized
    fun onNewVideo(id: String?) {
        if (id == videoId) return
        videoId = id
        original = null
        originalLabel = null
        chosen = null
        manual = null
        confirmed = false
        notified = false
    }

    @Synchronized
    fun decide(labels: Collection<String?>): String? {
        val tracks = labels.filterNotNull().distinct().map { Label.parse(it) }
        if (tracks.map { it.primary }.distinct().size < 2) return null
        val orig = tracks.firstOrNull { it.original } ?: return null
        original = orig.primary
        originalLabel = orig.raw

        val wanted = manual ?: learned(orig.primary)
        android.util.Log.d("ToobAudio", "video=$videoId tracks=${tracks.map { it.raw }} original=${orig.primary} wanted=$wanted manual=$manual")
        val pick = if (wanted == ORIGINAL) null else
            tracks.filter { !it.original && !it.descriptive && it.primary == wanted }.minByOrNull { if (it.auto) 1 else 0 }

        val id = videoId
        if (pick != null) {
            chosen = wanted
            if (manual == null && !notified && id != null) {
                notified = true
                val l = listener
                if (l != null) main.post { l.onAutoDub(id, pick.primary, orig.primary) }
            }
            return pick.raw
        }
        chosen = ORIGINAL
        return orig.raw
    }

    @Synchronized
    fun onManualChoice(label: String?) {
        if (label == null) return
        val l = Label.parse(label)
        val choice = if (l.original) ORIGINAL else l.primary
        manual = choice
        chosen = choice
        val orig = original ?: return
        val id = videoId ?: return
        record(orig, Entry(id, choice, 3))
    }

    @Synchronized
    fun onWatchedAWhile() {
        if (confirmed || manual != null) return
        val orig = original ?: return
        val id = videoId ?: return
        val choice = chosen ?: return
        confirmed = true
        record(orig, Entry(id, choice, 1))
    }

    @Synchronized
    fun originalLabel(): String? = originalLabel

    @Synchronized
    fun summary(): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (key in prefs.all.keys.sorted()) {
            if (!key.startsWith(KEY_PREFIX)) continue
            val lang = key.removePrefix(KEY_PREFIX)
            if (load(lang).isNotEmpty()) result[lang] = learned(lang)
        }
        return result
    }

    @Synchronized
    fun reset() {
        prefs.edit().clear().apply()
    }

    private fun learned(lang: String): String {
        val entries = load(lang)
        if (entries.isEmpty()) return ORIGINAL
        val score = HashMap<String, Double>()
        val manualCount = HashMap<String, Int>()
        entries.forEachIndexed { i, e ->
            score[e.choice] = (score[e.choice] ?: 0.0) + e.weight * Math.pow(DECAY, i.toDouble())
            if (e.weight >= 3) manualCount[e.choice] = (manualCount[e.choice] ?: 0) + 1
        }
        val origScore = score[ORIGINAL] ?: 0.0
        val best = score.filterKeys { it != ORIGINAL && (manualCount[it] ?: 0) >= MANUAL_TO_LEARN }.maxByOrNull { it.value }
        return if (best != null && best.value > origScore) best.key else ORIGINAL
    }

    private fun record(lang: String, entry: Entry) {
        val list = load(lang).filterNot { it.videoId == entry.videoId }.toMutableList()
        list.add(0, entry)
        while (list.size > MAX_ENTRIES) list.removeAt(list.lastIndex)
        prefs.edit().putString(KEY_PREFIX + lang, list.joinToString(";") { "${it.videoId}|${it.choice}|${it.weight}" }).apply()
    }

    private fun load(lang: String): List<Entry> {
        val raw = prefs.getString(KEY_PREFIX + lang, null) ?: return emptyList()
        return raw.split(';').mapNotNull { s ->
            val p = s.split('|')
            if (p.size == 3) p[2].toIntOrNull()?.let { Entry(p[0], p[1], it) } else null
        }
    }

    private class Label(val raw: String, val primary: String, val original: Boolean, val auto: Boolean, val descriptive: Boolean) {
        companion object {
            fun parse(raw: String): Label {
                val open = raw.indexOf(" (")
                val name = if (open >= 0) raw.substring(0, open) else raw
                val acont = if (open >= 0) raw.substring(open + 2).trimEnd(')').lowercase(Locale.ROOT) else ""
                val primary = name.trim().split('-', '_', '‑', '‐', '.', ' ').firstOrNull().orEmpty().lowercase(Locale.ROOT)
                return Label(raw, primary, acont == "original", acont.contains("auto"), acont == "descriptive")
            }
        }
    }

    companion object {
        const val ORIGINAL = "orig"
        private const val PREFS = "toob_audio_learning"
        private const val KEY_PREFIX = "lang_"
        private const val MAX_ENTRIES = 12
        private const val MANUAL_TO_LEARN = 2
        private const val DECAY = 0.85

        @Volatile
        private var instance: AudioLanguageLearner? = null

        @JvmStatic
        fun instance(context: Context): AudioLanguageLearner =
            instance ?: synchronized(this) { instance ?: AudioLanguageLearner(context).also { instance = it } }

        @JvmStatic
        fun parts(label: String): Pair<String, String> {
            val l = Label.parse(label)
            val open = label.indexOf(" (")
            return l.primary to (if (open >= 0) label.substring(open + 2).trimEnd(')').lowercase(Locale.ROOT) else "")
        }

        @JvmStatic
        @JvmOverloads
        fun displayName(code: String, inLocale: Locale = Locale.getDefault()): String {
            val name = Locale(code).getDisplayLanguage(inLocale)
            return if (name.isNullOrBlank() || name == code) code else name.replaceFirstChar { it.titlecase(inLocale) }
        }

        @JvmStatic
        fun localeOf(context: Context): Locale {
            val conf = context.resources.configuration
            @Suppress("DEPRECATION")
            return if (android.os.Build.VERSION.SDK_INT >= 24) conf.locales[0] else conf.locale
        }
    }
}
