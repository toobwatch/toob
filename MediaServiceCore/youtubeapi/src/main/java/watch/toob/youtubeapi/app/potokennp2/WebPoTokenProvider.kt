package watch.toob.youtubeapi.app.potokennp2

import watch.toob.youtubeapi.app.potokennp2.core.PoTokenResult
import watch.toob.sharedutils.helpers.DeviceHelpers
import watch.toob.sharedutils.mylogger.Log
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.youtubeapi.app.AppService
import watch.toob.youtubeapi.app.potokennp2.generators.PoTokenWebView
import watch.toob.youtubeapi.app.potokennp2.core.BadWebViewException
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenException
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenGenerator
import watch.toob.youtubeapi.app.potokennp2.misc.runOnMainThreadSync
import watch.toob.youtubeapi.app.potokennp2.visitor.VisitorService

internal object WebPoTokenProvider {
    val TAG = WebPoTokenProvider::class.simpleName
    private val webViewSupported by lazy { DeviceHelpers.isWebViewSupported() }
    @Volatile
    private var webViewBadImpl = false

    private object WebPoTokenGenLock
    private var webPoTokenVisitorData: String? = null
    private var webPoTokenStreamingPot: String? = null
    @Volatile
    private var webPoTokenGenerator: PoTokenGenerator? = null
    @Volatile
    private var expirationMs: Long = -1
    
    var poTokenFactory: PoTokenGenerator.Factory? = null
    
    fun getPoToken(videoId: String): PoTokenResult? {
        if (!isPotSupported()) {
            return null
        }

        try {
            return getPoToken(videoId = videoId, forceRecreate = false)
        } catch (e: RuntimeException) {
            when (val cause = e.cause) {
                is BadWebViewException -> {
                    Log.e(TAG, "Could not obtain poToken because WebView is broken", e)
                    webViewBadImpl = true
                    return null
                }
                null -> throw e
                is RuntimeException -> throw cause
                else -> throw e
            }
        } catch (e: LinkageError) {
            Log.e(TAG, "Could not obtain poToken because of a missing platform API", e)
            webViewBadImpl = true
            return null
        }
    }

    private fun getPoToken(videoId: String, forceRecreate: Boolean): PoTokenResult {
        data class Quadruple<T1, T2, T3, T4>(val t1: T1, val t2: T2, val t3: T3, val t4: T4)

        val (poTokenGenerator, visitorData, streamingPot, hasBeenRecreated) =
            synchronized(WebPoTokenGenLock) {
                val shouldRecreate = webPoTokenGenerator == null || webPoTokenVisitorData == null || webPoTokenStreamingPot == null ||
                   forceRecreate || isPotExpired()

                if (shouldRecreate) {
                    webPoTokenVisitorData = VisitorService.getVisitorData()

                    release()

                    val context = AppService.instance().context
                    webPoTokenGenerator = try {
                        (poTokenFactory ?: PoTokenWebView)
                            .newPoTokenGenerator(context)
                    } catch (e: Exception) {
                        when (e) {
                            is BadWebViewException, is PoTokenException -> {
                                if (poTokenFactory != null && poTokenFactory != PoTokenWebView)
                                    PoTokenWebView.newPoTokenGenerator(context)
                                else
                                    throw e
                            }
                            else -> throw e
                        }
                    }

                    expirationMs = webPoTokenGenerator!!.expirationMs

                    webPoTokenStreamingPot = webPoTokenGenerator!!
                        .generatePoToken(webPoTokenVisitorData!!)
                }

                return@synchronized Quadruple(
                    webPoTokenGenerator!!,
                    webPoTokenVisitorData!!,
                    webPoTokenStreamingPot!!,
                    shouldRecreate
                )
            }

        val playerPot = try {
            if (videoId.isEmpty()) "" else poTokenGenerator.generatePoToken(videoId)
        } catch (throwable: Throwable) {
            if (hasBeenRecreated) {
                throw throwable
            } else {
                Log.e(TAG, "Failed to obtain poToken, retrying", throwable)
                return getPoToken(videoId = videoId, forceRecreate = true)
            }
        }

        Log.d(
            TAG,
            "poToken for $videoId: playerPot=$playerPot, " +
                    "streamingPot=$streamingPot, visitor_data=$visitorData"
        )

        return PoTokenResult(videoId, visitorData, playerPot, streamingPot)
    }

    fun isPotExpired() = System.currentTimeMillis() > expirationMs

    fun isPotSupported() = webViewSupported && !webViewBadImpl

    fun isWebViewSupported() = webViewSupported

    fun getUnsupportedCause(): String? = when {
        !webViewSupported -> "no WebView"
        webViewBadImpl -> "bad WebView"
        else -> null
    }

    fun reset() {
        synchronized(WebPoTokenGenLock) {
            webPoTokenVisitorData = null
            webPoTokenStreamingPot = null
            expirationMs = -1
            release()
        }
    }

    fun release() {
        synchronized(WebPoTokenGenLock) {
            val old = webPoTokenGenerator
            webPoTokenGenerator = null
            old?.let { runOnMainThreadSync(3) { it.close() } }
        }
    }

    fun releaseInBackground() {
        val generator = webPoTokenGenerator ?: return

        RxHelper.runAsync { release(generator) }
    }

    private fun release(generator: PoTokenGenerator) {
        synchronized(WebPoTokenGenLock) {
            if (webPoTokenGenerator !== generator) {
                return
            }

            webPoTokenGenerator = null
            runOnMainThreadSync(3) { generator.close() }
        }
    }
}
