package watch.toob.youtubeapi.app.potokennp2.generators

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.annotation.MainThread
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import watch.toob.googlecommon.common.helpers.ConnectionErrors
import watch.toob.googlecommon.common.helpers.DefaultHeaders
import watch.toob.sharedutils.mylogger.Log
import watch.toob.sharedutils.okhttp.OkHttpManager
import watch.toob.youtubeapi.app.potokennp2.core.BadWebViewException
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenException
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenGenerator
import watch.toob.youtubeapi.app.potokennp2.core.RendererGoneException
import watch.toob.youtubeapi.app.potokennp2.core.buildExceptionForJsError
import watch.toob.youtubeapi.app.potokennp2.misc.destroyBotGuard
import watch.toob.youtubeapi.app.potokennp2.misc.evaluateJavascriptLegacy
import watch.toob.youtubeapi.app.potokennp2.misc.hasThermalServiceBug
import watch.toob.youtubeapi.app.potokennp2.misc.hasUsbServiceBug
import watch.toob.youtubeapi.app.potokennp2.misc.onRendererGone
import watch.toob.youtubeapi.app.potokennp2.misc.parseDescrambledChallengeData
import watch.toob.youtubeapi.app.potokennp2.misc.parseIntegrityTokenData
import watch.toob.youtubeapi.app.potokennp2.misc.parseLooseJSON
import watch.toob.youtubeapi.app.potokennp2.misc.potLibPrefix
import watch.toob.youtubeapi.app.potokennp2.misc.runOnMainThread
import watch.toob.youtubeapi.app.potokennp2.misc.stringToU8
import watch.toob.youtubeapi.app.potokennp2.misc.u8ToBase64
import watch.toob.youtubeapi.common.helpers.AppClient
import io.reactivex.SingleEmitter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

internal class TvPoTokenWebView4 private constructor(
    context: Context,
    private val requestKey: () -> String,
    private val presetChallenge: String?,
    private val attClient: AppClient?,
    private var onInitDone: () -> Unit
) : PoTokenGenerator {
    private val webView = WebView(context)
    private val poTokenEmitters = mutableListOf<Pair<String, (String) -> Unit>>()
    @Volatile
    var initError: Throwable? = null
    override var expirationMs: Long = -1
        private set
    private var isRendererGone = false
    private var isClosed = false

    init {
        val webViewSettings = webView.settings
        webViewSettings.javaScriptEnabled = true
        setSafeBrowsingEnabled(webViewSettings, false)

        webViewSettings.userAgentString = USER_AGENT
        webViewSettings.blockNetworkLoads = true
        webViewSettings.domStorageEnabled = true

        webView.addJavascriptInterface(this, JS_INTERFACE)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                if (m.message().contains("Uncaught")) {

                    val message = m.message()
                        .removePrefix("Uncaught (in promise) ")
                    val fmt = "\"$message\", source: ${m.sourceId()} (${m.lineNumber()})"
                    Log.e(TAG, "This WebView implementation is broken: $fmt")

                    onInitializationErrorCloseAndCancel(BadWebViewException(fmt))
                }
                return super.onConsoleMessage(m)
            }
        }

        webView.onRendererGone { didCrash ->
            isRendererGone = true
            Log.e(TAG, "The WebView's renderer is gone, crashed: %s", didCrash)

            if (initError == null) onInitializationErrorCloseAndCancel(RendererGoneException(didCrash)) else close()
        }

        layOutAtScreenSize(context)
    }

    @MainThread
    private fun layOutAtScreenSize(context: Context) {
        val metrics = DisplayMetrics()
        val display = (context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)?.getDisplay(Display.DEFAULT_DISPLAY)

        if (display != null) display.getRealMetrics(metrics) else metrics.setTo(context.resources.displayMetrics)

        webView.measure(
            View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY)
        )
        webView.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
    }

    private fun setSafeBrowsingEnabled(settings: WebSettings, enabled: Boolean) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            try {
                WebSettingsCompat.setSafeBrowsingEnabled(settings, enabled)
            } catch (e: AbstractMethodError) {
                e.printStackTrace()
            }
        }
    }

    private fun loadHtmlAndObtainBotguard(context: Context) {
        Log.d(TAG, "loadHtmlAndObtainBotguard() called")

        val html = context.assets.open("${potLibPrefix}po_token2.html").bufferedReader()
            .use { it.readText() }

        webView.loadDataWithBaseURL(
            "https://www.youtube.com",
            html.replaceFirst(
                "</script>",
                "\n$JS_INTERFACE.downloadAndRunBotguard()</script>"
            ),
            "text/html",
            "utf-8",
            null,
        )
    }

    @JavascriptInterface
    fun downloadAndRunBotguard() {
        keepInitError { downloadAndRunBotguardInt() }
    }

    private fun downloadAndRunBotguardInt() {
        Log.d(TAG, "downloadAndRunBotguard() called")

        val (parsedChallengeData, ytcfg) = presetChallenge?.let { Pair(parseDescrambledChallengeData(it), null) }
            ?: attClient?.let { getLegacyChallengeData(it) ?: return }
            ?: getChallengeFromHomepage() ?: getLegacyChallengeData() ?: return

        runOnMainThread {
            webView.evaluateJavascriptLegacy(
                """try {
                    if ($ytcfg)
                        yt = { config_: $ytcfg }
                    runBotGuard($parsedChallengeData).then(function (result) {
                        webPoSignalOutput = result.webPoSignalOutput
                        if (!webPoSignalOutput.length)
                            $JS_INTERFACE.onJsInitializationError("webPoSignalOutput is empty")
                        else
                            $JS_INTERFACE.onRunBotguardResult(result.botguardResponse)
                    }, function (error) {
                        $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                    })
                } catch (error) {
                    $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                }""",
                null
            )
        }
    }

    private fun getChallengeFromHomepage(): Pair<String, String?>? {
        val pageHtml = makeBotguardServiceRequest(
            "https://www.youtube.com",
            null,
            mapOf(
                "accept" to "*/*",
                "accept-language" to "en-US,en;q=0.7",
                "user-agent" to USER_AGENT,
            )
        ) ?: return null

        val ytcfgPattern = Pattern.compile("""ytcfg\.set\((\{.+?\})\);""", Pattern.DOTALL)
        val ytcfgMatcher = ytcfgPattern.matcher(pageHtml)
        val ytcfg: String?

        if (ytcfgMatcher.find()) {
            ytcfg = ytcfgMatcher.group(1)!!

        } else {
            ytcfg = null
            Log.w(TAG, "homepage-challenge: no ytcfg found (EVENT_ID missing)")
        }

        val attPattern = Pattern.compile("""window\.ytAtN\(\s*(\{[\s\S]*?\})\s*\)""")
        val attMatcher = attPattern.matcher(pageHtml)

        if (!attMatcher.find()) {
            Log.w(TAG, "homepage-challenge: no ytAtN challenge in page")
            return null
        }

        val attData = parseLooseJSON(attMatcher.group(1)!!)

        val rawChallengeData = attData["R"]

        if (rawChallengeData == null || !rawChallengeData.contains("bgChallenge")
            || !rawChallengeData.contains("program")
            || !rawChallengeData.contains("interpreterUrl")) {
            Log.w(TAG, "homepage-challenge: ytAtN payload missing bgChallenge")
            return null
        }

        Log.d(TAG, "Using challenge from the homepage (patched)")

        return Pair(parseDescrambledChallengeData(rawChallengeData), ytcfg)
    }

    private fun getLegacyChallengeData(client: AppClient = AppClient.WEB): Pair<String, String?>? {
        val responseBody = makeBotguardServiceRequest(
            "https://www.youtube.com/youtubei/v1/att/get?prettyPrint=false",
            """
                {
                            context: {
                                client: {
                                    clientName: "${client.clientName}",
                                    clientVersion: "${client.clientVersion}",
                                },
                            },
                            engagementType: "ENGAGEMENT_TYPE_UNBOUND",
                 }
            """,
            mapOf(
                "Content-Type" to "application/json"
            )
        ) ?: return null

        Log.d(TAG, "Using challenge from /att/get (legacy fallback)")

        return Pair(parseDescrambledChallengeData(responseBody), null)
    }

    @JavascriptInterface
    fun onJsInitializationError(error: String) {
        Log.e(TAG, error)
        onInitializationErrorCloseAndCancel(buildExceptionForJsError(error))
    }

    @JavascriptInterface
    fun onRunBotguardResult(botguardResponse: String) {
        keepInitError { onRunBotguardResultInt(botguardResponse) }
    }

    private fun onRunBotguardResultInt(botguardResponse: String) {
        Log.d(TAG, "botguardResponse: $botguardResponse")

        val key = try {
            requestKey()
        } catch (e: Exception) {
            onInitializationErrorCloseAndCancel(e)
            return
        }

        val responseBody = makeBotguardServiceRequest(
            "https://www.youtube.com/api/jnn/v1/GenerateIT",
            "[ \"${key}\", \"$botguardResponse\" ]",
        ) ?: return

        Log.d(TAG, "GenerateIT response: $responseBody")
        val (integrityToken, expirationTimeInSeconds) = try {
            parseIntegrityTokenData(responseBody)
        } catch (e: PoTokenException) {
            onInitializationErrorCloseAndCancel(e)
            return
        }

        expirationMs = System.currentTimeMillis() + ((expirationTimeInSeconds - 600) * 1_000)

        runOnMainThread {
            webView.evaluateJavascriptLegacy(
                """try {
                        getMinter = webPoSignalOutput[0]
                        mintCallback = getMinter($integrityToken)
                        if (typeof mintCallback === 'undefined')
                            $JS_INTERFACE.onJsInitializationError("mintCallback is not defined")
                        ${JS_INTERFACE}.onJsInitializationDone($expirationTimeInSeconds)
                        webPoSignalOutput = null
                        getMinter = null
                    } catch (error) {
                        ${JS_INTERFACE}.onJsInitializationError(error + "\n" + error.stack)
                    }""",
                null
            )
        }
    }

    @JavascriptInterface
    fun onJsInitializationDone(expirationTimeInSeconds: Long) {
        Log.d(TAG, "initialization finished, expiration=${expirationTimeInSeconds}s")
        onInitDone()
    }

    override fun generatePoToken(identifier: String): String {
        Log.d(TAG, "generatePoToken() called with identifier $identifier")

        initError?.let { throw it }

        val latch = CountDownLatch(1)
        lateinit var pot: String

        addPoTokenEmitter(identifier) {
            pot = it
            latch.countDown()
        }

        val u8Identifier = stringToU8(identifier)

        runOnMainThread {
            webView.evaluateJavascriptLegacy(
                """try {
                        poTokenU8 = obtainPoToken($u8Identifier)
                        poTokenU8String = ""
                        for (i = 0; i < poTokenU8.length; i++) {
                            if (i != 0) poTokenU8String += ","
                            poTokenU8String += poTokenU8[i]
                        }
                        $JS_INTERFACE.onObtainPoTokenResult("$identifier", poTokenU8String)
                        poTokenU8 = null
                        poTokenU8String = null
                    } catch (error) {
                        $JS_INTERFACE.onObtainPoTokenError("$identifier", error + "\n" + error.stack)
                    }""",
                null
            )
        }

        latch.await(10, TimeUnit.SECONDS)

        initError?.let { throw it }

        return pot
    }

    @JavascriptInterface
    fun onObtainPoTokenError(identifier: String, error: String) {
        val msg = "onObtainPoTokenError: identifier=$identifier error=$error"
        Log.e(TAG, msg)
        onInitializationErrorCloseAndCancel(buildExceptionForJsError(msg))
    }

    @JavascriptInterface
    fun onObtainPoTokenResult(identifier: String, poTokenU8: String) {
        Log.d(TAG, "Generated poToken (before decoding): identifier=$identifier poTokenU8=$poTokenU8")
        val poToken = u8ToBase64(poTokenU8)

        Log.d(TAG, "Generated poToken: identifier=$identifier poToken=$poToken")
        popPoTokenEmitter(identifier)?.invoke(poToken)
    }

    private fun addPoTokenEmitter(identifier: String, emitter: (String) -> Unit) {
        synchronized(poTokenEmitters) {
            poTokenEmitters.add(Pair(identifier, emitter))
        }
    }

    private fun popPoTokenEmitter(identifier: String): ((String) -> Unit)? {
        return synchronized(poTokenEmitters) {
            poTokenEmitters.indexOfFirst { it.first == identifier }.takeIf { it >= 0 }?.let {
                poTokenEmitters.removeAt(it).second
            }
        }
    }

    private fun popAllPoTokenEmitters(): List<Pair<String, (String) -> Unit>> {
        return synchronized(poTokenEmitters) {
            val result = poTokenEmitters.toList()
            poTokenEmitters.clear()
            result
        }
    }

    private fun makeBotguardServiceRequest(
        url: String,
        data: String?,
        headers: Map<String, String> = emptyMap()
    ): String? {
        val response = OkHttpManager.instance().doRequest(
            url,
            mapOf(
                "User-Agent" to USER_AGENT,
                "Accept" to "application/json",
                "Content-Type" to "application/json+protobuf",
                "x-goog-api-key" to GOOGLE_API_KEY,
                "x-user-agent" to "grpc-web-javascript/0.1",
            ) + headers,
            data,
            null
        )

        val httpCode = response.code()

        if (httpCode != 200) {
            onInitializationErrorCloseAndCancel(PoTokenException("Invalid response code: $httpCode"))
        }

        if (response.body() == null) {
            onInitializationErrorCloseAndCancel(PoTokenException("Response body is empty. Response code: $httpCode"))
        }

        return response.body()?.string()
    }

    private inline fun keepInitError(block: () -> Unit) {
        try {
            block()
        } catch (e: Throwable) {
            Log.e(TAG, "Initialization failed: $e")

            if (initError == null) {
                onInitializationErrorCloseAndCancel(if (ConnectionErrors.isConnectionError(e)) e
                    else BadWebViewException("${e::class.simpleName}: ${e.message}", e))
            }
        }
    }

    private fun onInitializationErrorCloseAndCancel(error: Throwable) {
        initError = error
        popAllPoTokenEmitters().forEach { (_, emitter) -> emitter("") }
        runOnMainThread {
            close()
            onInitDone()
        }
    }

    @MainThread
    override fun close() {
        if (isClosed) {
            return
        }

        isClosed = true
        webView.destroyBotGuard(isRendererGone)
    }

    companion object : PoTokenGenerator.Factory {
        private val TAG = TvPoTokenWebView4::class.simpleName
        private const val GOOGLE_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        private const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        internal val USER_AGENT: String = DefaultHeaders.APP_USER_AGENT
        private const val JS_INTERFACE = "PoTokenWebView"
        private const val BASE_URL = "https://jnn-pa.googleapis.com"

        override fun newPoTokenGenerator(context: Context): PoTokenGenerator = newPoTokenGenerator(context, { REQUEST_KEY }, null)

        fun newPoTokenGenerator(
            context: Context, requestKey: () -> String, presetChallenge: String?, attClient: AppClient? = null
        ): PoTokenGenerator {
            if (hasThermalServiceBug(context)) {
                throw BadWebViewException("ThermalService isn't available")
            }

            if (hasUsbServiceBug(context)) {
                throw BadWebViewException("Usb service isn't available")
            }

            val latch = CountDownLatch(1)

            lateinit var potWv: TvPoTokenWebView4
            var initError: Throwable? = null

            runOnMainThread {
                potWv = try {
                    TvPoTokenWebView4(context, requestKey, presetChallenge, attClient) { latch.countDown() }
                } catch (e: Throwable) {
                    initError = BadWebViewException("${e::class.simpleName}: ${e.message}")
                    latch.countDown()
                    return@runOnMainThread
                }
                potWv.loadHtmlAndObtainBotguard(context)
            }

            val completed = latch.await(20, TimeUnit.SECONDS)

            initError?.let { throw it }
            potWv.initError?.let { throw it }
            if (!completed) throw PoTokenException("${TAG}: failed to initialize within the specified time")

            return potWv
        }
    }
}