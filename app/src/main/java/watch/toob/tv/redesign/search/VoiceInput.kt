package watch.toob.tv.redesign.search

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import watch.toob.common.misc.MotherActivity
import watch.toob.common.prefs.SearchData
import watch.toob.sharedutils.helpers.MessageHelpers
import watch.toob.sharedutils.helpers.PermissionHelpers
import watch.toob.tv.R

class VoiceInput(private val activity: MotherActivity) {
    var available by mutableStateOf(false)
        private set
    var listening by mutableStateOf(false)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var session = 0
    private var failures = 0
    private var broken = false
    private var denied = false
    private var lastToggleAt = 0L
    private var onText: (String, Boolean) -> Unit = { _, _ -> }
    private val timeout = Runnable { end() }

    init {
        refresh()
    }

    fun refresh() {
        available = !broken && (!denied || usesIntent() || PermissionHelpers.hasMicPermissions(activity)) && isSupported()
    }

    fun toggle(onText: (String, Boolean) -> Unit) {
        val now = SystemClock.uptimeMillis()
        val held = now - lastToggleAt < HOLD_MS
        lastToggleAt = now
        if (held) return
        if (listening) stop() else start(onText)
    }

    fun start(onText: (String, Boolean) -> Unit) {
        if (!available || listening || activity.isFinishing) return
        this.onText = onText
        val current = ++session
        when {
            usesIntent() -> openRecognizer(current)
            PermissionHelpers.hasMicPermissions(activity) -> listen(current)
            else -> {
                activity.addOnPermissions { code, _, _ ->
                    if (code != PermissionHelpers.REQUEST_MIC) return@addOnPermissions
                    if (!PermissionHelpers.hasMicPermissions(activity)) {
                        denied = true
                        refresh()
                    } else if (current == session) handler.post { if (current == session) listen(current) }
                }
                PermissionHelpers.verifyMicPermissions(activity)
            }
        }
    }

    fun stop() {
        session++
        end()
    }

    fun pause() {
        if (listening) stop()
    }

    private fun usesIntent() = SearchData.instance(activity).speechRecognizerType == SearchData.SPEECH_RECOGNIZER_INTENT

    private fun isSupported(): Boolean =
        if (usesIntent()) runCatching { speechIntent().resolveActivity(activity.packageManager) != null }.getOrDefault(false)
        else runCatching { SpeechRecognizer.isRecognitionAvailable(activity) }.getOrDefault(false) && hasDefaultService()

    private fun hasDefaultService(): Boolean =
        runCatching { !Settings.Secure.getString(activity.contentResolver, "voice_recognition_service").isNullOrBlank() }.getOrDefault(true)

    private fun speechIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)

    private fun openRecognizer(current: Int) {
        activity.addOnResult { code, result, data ->
            if (code != VOICE_REQUEST || result != Activity.RESULT_OK || current != session) return@addOnResult
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull { it.isNotBlank() }?.let { onText(it, true) }
        }
        try {
            activity.startActivityForResult(speechIntent(), VOICE_REQUEST)
        } catch (e: Exception) {
            fail(true)
        }
    }

    private fun listen(current: Int) {
        if (activity.isFinishing || activity.isDestroyed) return
        try {
            val created = SpeechRecognizer.createSpeechRecognizer(activity)
            recognizer = created
            created.setRecognitionListener(Listener(current))
            created.startListening(speechIntent().putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
            listening = true
            keepWaiting()
        } catch (e: Exception) {
            fail(true)
        }
    }

    private fun keepWaiting() {
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, SILENCE_MS)
    }

    private fun end() {
        handler.removeCallbacks(timeout)
        listening = false
        val old = recognizer ?: return
        recognizer = null
        runCatching { old.setRecognitionListener(null) }
        handler.post { runCatching { old.destroy() } }
    }

    private fun fail(final: Boolean) {
        session++
        end()
        broken = final || ++failures >= MAX_FAILURES
        refresh()
        MessageHelpers.showMessage(activity, if (broken) R.string.not_supported_by_device else R.string.toob_try_again_later)
    }

    private inner class Listener(private val current: Int) : RecognitionListener {
        private fun textOf(results: Bundle?) =
            results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull { !it.isNullOrBlank() }

        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() {
            if (current == session) keepWaiting()
        }

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            if (current == session) keepWaiting()
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            if (current != session) return
            keepWaiting()
            textOf(partialResults)?.let { onText(it, false) }
        }

        override fun onResults(results: Bundle?) {
            if (current != session) return
            failures = 0
            session++
            textOf(results)?.let { onText(it, true) }
            end()
        }

        override fun onError(error: Int) {
            if (current != session) return
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> stop()
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail(true)
                else -> fail(false)
            }
        }
    }

    private companion object {
        const val VOICE_REQUEST = 7341
        const val HOLD_MS = 700L
        const val SILENCE_MS = 12_000L
        const val MAX_FAILURES = 2
    }
}
