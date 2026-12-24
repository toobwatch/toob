package watch.toob.tv.redesign.transfer

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.common.transfer.TransferDevice
import watch.toob.common.transfer.TransferError
import watch.toob.common.transfer.TransferLink
import watch.toob.common.transfer.TransferReceiver
import watch.toob.common.transfer.TransferSection
import watch.toob.common.transfer.TransferSender
import watch.toob.common.transfer.TransferState

internal enum class TransferStep { START, RECEIVE, ENTER, CONFIRM, SEND }

internal enum class TransferExit { BACK, HOME, QUIET }

@Stable
internal class TransferFlow(private val context: Context, private val scope: CoroutineScope, private val onExit: (TransferExit) -> Unit) {
    var step by mutableStateOf(TransferStep.START)
        private set
    var state by mutableStateOf<TransferState>(TransferState.Preparing)
        private set
    var digits by mutableStateOf("")
        private set
    var isWrong by mutableStateOf(false)
        private set
    var self by mutableStateOf<TransferDevice?>(null)
        private set
    var link by mutableStateOf<TransferLink?>(null)
        private set
    var wasReceiving = true
        private set
    private var receiver: TransferReceiver? = null
    private var sender: TransferSender? = null
    private var following: Job? = null
    private var sending: Job? = null
    private var leaving: Job? = null
    private var isStopped = false
    private var isPaused = false
    private var tickedAt = 0L

    val isBusy: Boolean get() = step == TransferStep.SEND && state !is TransferState.Failed && state !is TransferState.Done ||
        step == TransferStep.RECEIVE && (state is TransferState.Running || state is TransferState.Done)
    val canCancel: Boolean get() = (state as? TransferState.Running)?.finished?.size != TransferSection.entries.size

    fun receive() {
        drop()
        wasReceiving = true
        step = TransferStep.RECEIVE
        val next = TransferReceiver(context)
        receiver = next
        self = next.self
        follow(next.state)
        next.start()
    }

    fun enter(wrong: Boolean = false) {
        drop()
        wasReceiving = false
        link = null
        digits = ""
        isWrong = wrong
        step = TransferStep.ENTER
    }

    fun ask(target: TransferLink) {
        if (isBusy) return
        drop()
        wasReceiving = false
        link = target
        step = TransferStep.CONFIRM
    }

    fun add(digit: Char) {
        if (step != TransferStep.ENTER || digits.length >= CODE_SIZE) return
        isWrong = false
        digits += digit
        if (digits.length < CODE_SIZE) return
        sending?.cancel()
        sending = scope.launch {
            delay(SHOW_LAST_MS)
            send()
        }
    }

    fun remove(): Boolean {
        if (digits.isEmpty()) return false
        sending?.cancel()
        digits = digits.dropLast(1)
        return true
    }

    fun send() {
        val target = link
        val code = digits
        if (target == null && code.length != CODE_SIZE) return enter()
        drop()
        wasReceiving = false
        step = TransferStep.SEND
        val next = TransferSender(context)
        sender = next
        self = next.self
        follow(next.state)
        if (target != null) next.send(target) else next.send(code)
    }

    fun retry() {
        val error = (state as? TransferState.Failed)?.error
        when {
            wasReceiving -> receive()
            error == TransferError.NOT_FOUND || error == TransferError.NO_WIFI -> send()
            else -> enter()
        }
    }

    fun cancel() {
        if (receiver?.isSaving == true) return
        if (step == TransferStep.CONFIRM || step == TransferStep.START) return onExit(TransferExit.BACK)
        drop()
        link = null
        step = TransferStep.START
    }

    fun back() {
        when {
            state is TransferState.Done && step == TransferStep.RECEIVE -> home()
            state is TransferState.Done && step == TransferStep.SEND -> onExit(TransferExit.BACK)
            step == TransferStep.ENTER && remove() -> Unit
            else -> cancel()
        }
    }

    fun home() {
        val done = receiver
        if (done != null) done.close() else onExit(TransferExit.HOME)
    }

    fun signIn() {
        context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE).edit().remove(SKIPPED).putBoolean(WISH, true).commit()
        home()
    }

    fun wake() {
        isStopped = false
        leaving?.cancel()
    }

    fun resume() {
        if (!isPaused) return
        isPaused = false
        if (step == TransferStep.RECEIVE) receive()
    }

    fun pause() {
        isStopped = true
        val open = receiver ?: return
        when (open.state.value) {
            is TransferState.Waiting, TransferState.Preparing -> {
                isPaused = true
                drop()
                state = TransferState.Preparing
            }
            is TransferState.Done -> leaveLater()
            else -> Unit
        }
    }

    private fun leaveLater() {
        leaving?.cancel()
        leaving = scope.launch {
            delay(AWAY_MS)
            while (PlaybackPresenter.instance(context).isPlaying) delay(PLAYING_CHECK_MS)
            receiver?.close(false)
            onExit(TransferExit.QUIET)
        }
    }

    fun reset() {
        if (receiver?.isSaving == true) return
        drop()
        link = null
        digits = ""
        step = TransferStep.START
    }

    fun close() = drop()

    private fun drop() {
        following?.cancel()
        sending?.cancel()
        leaving?.cancel()
        receiver?.close(!isStopped)
        receiver = null
        sender?.close()
        sender = null
    }

    private fun follow(states: StateFlow<TransferState>) {
        state = states.value
        tickedAt = SystemClock.elapsedRealtime()
        following = scope.launch { states.collectLatest(::show) }
    }

    private suspend fun show(next: TransferState) {
        if (next is TransferState.Done && isStopped && receiver != null) leaveLater()
        when (next) {
            is TransferState.Running -> tick(next.other, next.progress, next.finished)
            is TransferState.Done -> {
                tick(next.other, 1f, TransferSection.entries.toSet())
                delay(TICK_MS)
                state = next
            }
            is TransferState.Failed -> if (next.error == TransferError.WRONG_CODE && !wasReceiving && link == null) enter(wrong = true) else state = next
            else -> state = next
        }
    }

    private suspend fun tick(other: TransferDevice?, progress: Float, finished: Set<TransferSection>) {
        var shown = state as? TransferState.Running ?: TransferState.Running(other, 0f, emptySet()).also { tickedAt = SystemClock.elapsedRealtime() }
        shown = shown.copy(other = other ?: shown.other)
        state = shown
        for (section in TransferSection.entries) {
            if (section !in finished || section in shown.finished) continue
            delay((tickedAt + TICK_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            tickedAt = SystemClock.elapsedRealtime()
            val done = shown.finished + section
            shown = shown.copy(progress = maxOf(shown.progress, done.size / TransferSection.entries.size.toFloat() * progress.coerceAtLeast(0.25f)), finished = done)
            state = shown
        }
        state = shown.copy(progress = maxOf(shown.progress, progress))
    }

    companion object {
        const val CODE_SIZE = 6
        const val MEMORY = "toob_ui"
        const val WISH = "signin_wish"
        private const val SKIPPED = "signin_skipped"
        private const val SHOW_LAST_MS = 260L
        private const val TICK_MS = 420L
        private const val AWAY_MS = 60_000L
        private const val PLAYING_CHECK_MS = 5_000L
    }
}
