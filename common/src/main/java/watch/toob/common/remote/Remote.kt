package watch.toob.common.remote

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import watch.toob.sharedutils.helpers.AppInfoHelpers
import watch.toob.sharedutils.mylogger.Log
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RemoteMessage(
    val id: String,
    val title: String,
    val text: String,
    val level: String,
    val modal: Boolean,
)

object Remote {
    private const val TAG = "Remote"
    private const val SERVER = "https://api.toob.watch"
    private const val PREFS = "toob_remote"
    private const val CRASH_FILE = "toob_crash.txt"
    private const val MAX_BODY = 512 * 1024
    private const val UPDATE_RETRY_MINUTES = 15L
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "toob-remote").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArraySet<Runnable>()

    private val server: String by lazy {
        if (!app.packageName.endsWith(".dev")) return@lazy SERVER
        runCatching {
            Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, "debug.toob.server") as String
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: SERVER
    }

    private val isTestDevice by lazy {
        server == SERVER && (app.packageName.endsWith(".dev") || Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish")
    }

    @Volatile
    private var config = JSONObject()
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences

    @JvmStatic
    @Synchronized
    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        config = runCatching { JSONObject(prefs.getString("config", "{}")!!) }.getOrDefault(JSONObject())
        if (!prefs.contains("bucket")) prefs.edit().putInt("bucket", (0..99).random()).apply()
    }

    @JvmStatic
    fun countSession(context: Context) {
        init(context)
        prefs.edit().putInt("sessions", prefs.getInt("sessions", 0) + 1).apply()
    }

    @JvmStatic
    fun refresh(context: Context) {
        init(context)
        worker.execute {
            attempt("config") { refreshConfig() }
            attempt("crash") { sendCrash() }
            attempt("checkin") { checkIn() }
        }
    }

    fun addListener(listener: Runnable) = listeners.add(listener)

    fun removeListener(listener: Runnable) = listeners.remove(listener)

    @JvmStatic
    fun value(key: String, fallback: String): String =
        config.optJSONObject("vals")?.optString(key)?.takeIf { it.isNotBlank() } ?: fallback

    @JvmStatic
    fun isEnabled(key: String): Boolean {
        val flags = config.optJSONArray("flags") ?: return true
        for (i in 0 until flags.length()) {
            val flag = flags.optJSONObject(i) ?: continue
            if (flag.optString("k") != key) continue
            val targeted = inRange(flag.optString("v")) && contains(flag.optJSONArray("d"), deviceType()) &&
                contains(flag.optJSONArray("c"), config.optString("country"))
            return if (targeted) flag.optBoolean("on", true) && bucket() < flag.optInt("pct", 100) else true
        }
        return true
    }

    fun blockedMessage(): String? {
        val version = version()
        config.optJSONObject("locks")?.optString(version)?.takeIf { it.isNotBlank() }?.let { return it }
        val min = value("min_version", "")
        return if (min.isNotEmpty() && code(version) < code(min)) "" else null
    }

    fun nextMessage(): RemoteMessage? {
        val list = config.optJSONArray("notes") ?: return null
        val seen = prefs.getStringSet("seen", emptySet())!!
        val now = System.currentTimeMillis()
        for (i in 0 until list.length()) {
            val n = list.optJSONObject(i) ?: continue
            val id = n.optString("id")
            val lang = n.optString("lang", "*")
            if (id in seen || lang != "*" && lang != language()) continue
            if (n.optLong("von") > now || n.optLong("bis").let { it in 1 until now }) continue
            if (!inRange(n.optString("vers")) || !contains(n.optJSONArray("dev"), deviceType())) continue
            val level = n.optString("imp", "info")
            return RemoteMessage(id, n.optString("t"), n.optString("x"), level, n.optString("mode") == "modal" || level == "crit")
        }
        return null
    }

    fun markSeen(message: RemoteMessage) {
        val seen = prefs.getStringSet("seen", emptySet())!!
        prefs.edit().putStringSet("seen", (seen + message.id).toList().takeLast(200).toSet()).apply()
    }

    @JvmStatic
    fun updateUrl(context: Context): String {
        init(context)
        return "$server/v1/update?c=${code(version())}&d=${deviceType()}&b=${bucket()}"
    }

    @JvmStatic
    fun isUpdateCheckDue(context: Context): Boolean {
        init(context)
        val hours = value("update_check_hours", "12").toLongOrNull()?.coerceIn(1, 168) ?: 12
        val now = System.currentTimeMillis()
        if (prefs.getLong("update_at", 0) in (now - TimeUnit.HOURS.toMillis(hours))..now) return false
        return prefs.getLong("update_try_at", 0) !in (now - TimeUnit.MINUTES.toMillis(UPDATE_RETRY_MINUTES))..now
    }

    @JvmStatic
    fun markUpdateTried(context: Context) {
        init(context)
        prefs.edit().putLong("update_try_at", System.currentTimeMillis()).apply()
    }

    @JvmStatic
    fun markUpdateChecked(context: Context) {
        init(context)
        prefs.edit().putLong("update_at", System.currentTimeMillis()).apply()
    }

    @JvmStatic
    fun feedbackUrl(context: Context): String {
        init(context)
        return "https://toob.watch/feedback?v=${version()}&d=${deviceType()}&l=${language()}"
    }

    @JvmStatic
    var isStatsEnabled: Boolean
        get() = prefs.getBoolean("stats", true)
        set(value) = prefs.edit().putBoolean("stats", value).apply()

    @JvmStatic
    var isCrashReportEnabled: Boolean
        get() = prefs.getBoolean("crashes", true)
        set(value) {
            prefs.edit().putBoolean("crashes", value).apply()
            if (!value) File(app.filesDir, CRASH_FILE).delete()
        }

    @JvmStatic
    fun recordCrash(error: Throwable) {
        if (!::app.isInitialized || !isCrashReportEnabled) return
        runCatching {
            val out = StringBuilder(version()).append('\n')
            var current: Throwable? = error
            var depth = 0
            while (current != null && depth < 4) {
                if (depth > 0) out.append("Caused by: ")
                out.append(current.javaClass.name).append('\n')
                current.stackTrace.take(if (depth == 0) 24 else 10).forEach { out.append("at ").append(it).append('\n') }
                current = current.cause?.takeIf { it !== current }
                depth++
            }
            File(app.filesDir, CRASH_FILE).writeText(out.toString())
        }
    }

    private fun attempt(name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "$name: ${e.javaClass.simpleName}")
        }
    }

    private fun refreshConfig() {
        val hours = value("config_hours", "6").toLongOrNull()?.coerceIn(0, 48) ?: 6
        val now = System.currentTimeMillis()
        if (prefs.getLong("config_at", 0) in (now - TimeUnit.HOURS.toMillis(hours))..now) return
        val text = request("GET", "/v1/config", null) ?: return
        val fresh = JSONObject(text)
        if (!fresh.has("flags")) return
        config = fresh
        prefs.edit().putString("config", text).putLong("config_at", now).apply()
        main.post { listeners.forEach { it.run() } }
    }

    private fun sendCrash() {
        val file = File(app.filesDir, CRASH_FILE)
        if (!file.exists()) return
        val lines = file.readText()
        if (!isTestDevice && isCrashReportEnabled && isEnabled("crashes")) {
            val body = origin(lines.substringBefore('\n')).put("stack", lines.substringAfter('\n').take(6000))
            if (request("POST", "/v1/crash", body) == null) return
        }
        file.delete()
    }

    private fun checkIn() {
        if (isTestDevice || !isStatsEnabled || !isEnabled("stats")) return
        val today = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())
        val last = prefs.getLong("day", 0)
        if (last == today) return
        val body = origin(version())
            .put("g", if (last == 0L) JSONObject.NULL else (today - last).coerceIn(1, 31))
            .put("s", prefs.getInt("sessions", 1).coerceAtLeast(1))
        if (request("POST", "/v1/checkin", body) != null) prefs.edit().putLong("day", today).putInt("sessions", 0).apply()
    }

    private fun origin(version: String) = JSONObject().put("v", version).put("d", deviceType()).put("l", language())

    private fun request(method: String, path: String, body: JSONObject?): String? {
        val connection = URL(server + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", "TOOB")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            if (connection.responseCode != 200) return null
            return connection.inputStream.use { it.readBytes() }.takeIf { it.size <= MAX_BODY }?.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    private fun bucket() = prefs.getInt("bucket", 0)

    private fun version() = AppInfoHelpers.getAppVersionName(app).orEmpty()

    fun language(): String {
        val locale = app.resources.configuration.locale ?: Locale.getDefault()
        return when (val code = Locale.getDefault().language.ifBlank { locale.language }.ifBlank { "en" }) {
            "he" -> "iw"
            "id" -> "in"
            "no", "nn" -> "nb"
            "mo" -> "ro"
            "pt" -> if (Locale.getDefault().country == "BR") "pt-BR" else "pt"
            "zh" -> if (Locale.getDefault().script == "Hant" || Locale.getDefault().country in listOf("TW", "HK", "MO")) "zh-TW" else "zh"
            else -> code
        }
    }

    private fun contains(list: JSONArray?, value: String): Boolean =
        list == null || list.length() == 0 || (0 until list.length()).any { list.optString(it) == value }

    private fun code(version: String): Int {
        val parts = version.split('.', '-').map { it.toIntOrNull() ?: 0 }
        return (parts.getOrElse(0) { 0 }) * 10000 + (parts.getOrElse(1) { 0 }) * 100 + parts.getOrElse(2) { 0 }
    }

    private fun inRange(range: String): Boolean {
        val target = range.substringAfter(' ', "")
        if (target.isEmpty()) return true
        val own = code(version())
        return when (range.substringBefore(' ')) {
            "ab" -> own >= code(target)
            "bis" -> own <= code(target)
            "nur" -> own == code(target)
            else -> true
        }
    }

    private val device by lazy {
        val pm = app.packageManager
        when {
            pm.hasSystemFeature("amazon.hardware.fire_tv") -> "fire"
            pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || pm.hasSystemFeature("android.hardware.type.television") -> {
                val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
                if (home == "com.google.android.apps.tv.launcherx") "gtv" else "atv"
            }
            app.resources.configuration.smallestScreenWidthDp >= 600 -> "tab"
            else -> "ph"
        }
    }

    @JvmStatic
    fun deviceType(): String = device
}
