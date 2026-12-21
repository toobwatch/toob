package watch.toob.youtubeapi.app.potokennp2.misc

import android.content.Context
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.Keep
import androidx.annotation.MainThread
import androidx.annotation.RequiresApi
import watch.toob.sharedutils.mylogger.Log
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val TAG = "WebViewUtil"

private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

internal const val potLibPrefix = "potokennp2/"

internal fun hasThermalServiceBug(context: Context): Boolean {
    if (Build.VERSION.SDK_INT != 29)
        return false

    val powerService = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false

    return !ThermalServiceApi29.isAvailable(powerService)
}

@Keep
@RequiresApi(29)
private object ThermalServiceApi29 {
    fun isAvailable(powerService: PowerManager): Boolean {
        val listener = PowerManager.OnThermalStatusChangedListener {
        }

        return try {
            powerService.addThermalStatusListener(listener)
            powerService.removeThermalStatusListener(listener)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Thermal service check failed", e)
            false
        }
    }
}

internal fun hasUsbServiceBug(context: Context): Boolean {
    if (Build.VERSION.SDK_INT != 31)
        return false

    val manager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return false

    val deviceList = manager.getDeviceList()
    if (deviceList == null || deviceList.isEmpty()) {
        return false
    }

    for (device in deviceList.values) {
        if (device == null) {
            Log.e(TAG, "Found a null USB device in the system's device list")
            return true
        }

        try {
            val interfaceCount = device.interfaceCount
            Log.d(TAG, "Device: " + device.deviceName + ", Interface Count: " + interfaceCount)

        } catch (e: Exception) {
            return true
        }
    }

    return false
}

internal fun WebView.evaluateJavascriptLegacy(script: String, resultCallback: ValueCallback<String>?) {
    if (Build.VERSION.SDK_INT >= 19) {
        evaluateJavascript(script, resultCallback)
    } else {
        loadUrl("javascript:(function() { $script })();")
    }
}

internal fun WebView.onRendererGone(onGone: (didCrash: Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT >= 26) {
        webViewClient = RendererGoneClient(onGone)
    }
}

@RequiresApi(26)
private class RendererGoneClient(private val onGone: (didCrash: Boolean) -> Unit) : WebViewClient() {
    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        onGone(detail?.didCrash() ?: true)

        return true
    }
}

@MainThread
internal fun WebView.destroyBotGuard(isRendererGone: Boolean) {
    if (!isRendererGone) {
        clearHistory()
        clearCache(true)

        loadUrl("about:blank")

        onPause()
        removeAllViews()
    }

    destroy()
}

internal fun runOnMainThread(
    runnable: Runnable
) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
        runnable.run()
        return
    }
    if (!mainHandler.post(runnable)) {
        throw PoTokenException("Could not run on main thread")
    }
}

internal fun runOnMainThreadSync(waitSec: Long, block: () -> Unit): Boolean {
    val latch = CountDownLatch(1)

    runOnMainThread {
        runCatching { block() }.onFailure { Log.w(TAG, "runOnMainThreadSync: block failed", it) }
        latch.countDown()
    }

    return latch.await(waitSec, TimeUnit.SECONDS)
}