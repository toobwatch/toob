package watch.toob.common.transfer

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.common.utils.Utils
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.sharedutils.mylogger.Log
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.Semaphore

class TransferReceiver(context: Context) {
    private enum class Phase { OPEN, SAVING, SAVED, CLOSED }

    private val context = context.applicationContext
    private val network = TransferNetwork(this.context)
    private val data = TransferData(this.context)
    private val random = SecureRandom()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val states = MutableStateFlow<TransferState>(TransferState.Preparing)
    private val slots = Semaphore(MAX_PARALLEL)
    private val lock = Any()
    private var phase = Phase.OPEN
    private var isLeft = false
    private var isLeftInFront = false
    private var server: ServerSocket? = null
    private var listening: Job? = null
    private var channel: TransferChannel? = null
    private val sockets = HashSet<Socket>()
    private val frontEnd = Runnable(::restart)
    private val quietEnd = Runnable(::endQuietly)

    val state: StateFlow<TransferState> = states
    val self: TransferDevice by lazy(data::device)
    val isSaving: Boolean get() = synchronized(lock) { phase == Phase.SAVING || phase == Phase.SAVED }

    fun start() {
        scope.launch {
            try {
                open()
            } catch (e: IOException) {
                Log.e(TAG, "Can't listen: %s", e.message)
                fail(TransferError.NOT_FOUND)
            }
        }
    }

    fun close(isInFront: Boolean = true) {
        val open: TransferChannel?
        val waiting: List<Socket>
        val saved: Boolean
        synchronized(lock) {
            if (isLeft) return
            isLeft = true
            isLeftInFront = isInFront
            saved = phase == Phase.SAVED && states.value is TransferState.Done
            if (phase == Phase.OPEN) phase = Phase.CLOSED
            open = channel.takeIf { phase == Phase.CLOSED }
            waiting = if (phase == Phase.CLOSED) sockets.toList() else emptyList()
        }
        listening?.cancel()
        closeServer()
        if (saved) {
            end(isInFront)
            return
        }
        if (synchronized(lock) { phase } != Phase.CLOSED) return
        Thread({
            open?.let(TransferProtocol::cancel)
            waiting.forEach { runCatching { it.close() } }
            scope.cancel()
        }, "toob-transfer-end").start()
    }

    private fun open() {
        if (!network.isReady()) return fail(TransferError.NO_WIFI)
        val ticket = TransferTicket(random, SystemClock::elapsedRealtime)
        val server = ServerSocket()
        synchronized(lock) {
            if (phase != Phase.OPEN) return
            this.server = server
        }
        server.reuseAddress = false
        server.bind(InetSocketAddress(0), BACKLOG)
        val endsAt = SystemClock.elapsedRealtime() + ticket.leftMs
        listening = scope.launch {
            launch { network.answer(ticket.session, server.localPort) }
            launch { watch(ticket, server.localPort, endsAt) }
            launch { listen(server, ticket) }
        }
        if (synchronized(lock) { phase != Phase.OPEN }) listening?.cancel()
    }

    private suspend fun watch(ticket: TransferTicket, port: Int, endsAt: Long) {
        var known: String? = null
        while (SystemClock.elapsedRealtime() < endsAt) {
            val current = network.fingerprint()
            if (current != known) {
                known = current
                val addresses = network.addresses()
                val link = TransferLink(self.kind, self.name, ticket.session, ticket.secret, port, addresses).toText()
                synchronized(lock) {
                    if (phase == Phase.OPEN && channel == null) states.value = TransferState.Waiting(ticket.code, link.takeIf { addresses.isNotEmpty() }, endsAt)
                }
            }
            delay(minOf(NETWORK_CHECK_MS, maxOf(1L, endsAt - SystemClock.elapsedRealtime())))
        }
        if (ticket.close()) fail(TransferError.EXPIRED)
    }

    private fun CoroutineScope.listen(server: ServerSocket, ticket: TransferTicket) {
        while (isActive && !server.isClosed) {
            val socket = try {
                server.accept()
            } catch (e: IOException) {
                if (isActive && !server.isClosed) fail(TransferError.LOST)
                return
            }
            if (!network.isNear(socket.inetAddress) || !slots.tryAcquire()) {
                runCatching { socket.close() }
                continue
            }
            synchronized(lock) { sockets.add(socket) }
            this@TransferReceiver.scope.launch {
                try {
                    handle(socket, ticket)
                } finally {
                    slots.release()
                    synchronized(lock) { sockets.remove(socket) }
                    runCatching { socket.close() }
                }
            }
        }
    }

    private fun handle(socket: Socket, ticket: TransferTicket) {
        val limit = endAfter(socket, HANDSHAKE_MS)
        val opened = try {
            socket.soTimeout = READ_MS
            socket.tcpNoDelay = true
            TransferProtocol.openAsReceiver(TransferWire(socket.getInputStream(), socket.getOutputStream()), random, ticket)
        } catch (e: IOException) {
            Log.d(TAG, "Refused: %s", e.message)
            if (ticket.hasFailed) fail(TransferError.TOO_MANY)
            return
        } finally {
            limit.cancel()
        }
        synchronized(lock) {
            if (phase != Phase.OPEN) return
            channel = opened
            states.value = TransferState.Running(null, 0f, emptySet())
        }
        listening?.cancel()
        closeServer()
        receive(socket, opened)
    }

    private fun receive(socket: Socket, channel: TransferChannel) {
        val limit = endAfter(socket, TRANSFER_MS)
        var other: TransferDevice? = null
        val progress = object : TransferProtocol.Progress {
            override fun onDevice(device: TransferDevice) {
                other = device
                show(TransferState.Running(device, 0f, emptySet()))
            }

            override fun onProgress(sentBytes: Long, allBytes: Long, finished: Set<TransferSection>) =
                show(TransferState.Running(other, if (allBytes > 0) sentBytes / allBytes.toFloat() else 1f, finished))
        }
        try {
            socket.soTimeout = READ_MS
            val counts = TransferProtocol.receive(channel, self, progress) { packet ->
                limit.cancel()
                synchronized(lock) {
                    if (phase != Phase.OPEN) throw TransferException(TransferError.CANCELLED)
                    phase = Phase.SAVING
                }
                save(packet, other?.kind ?: TransferKind.PHONE)
            }
            val leave = synchronized(lock) {
                states.value = TransferState.Done(counts, other)
                isLeft
            }
            if (leave) end(synchronized(lock) { isLeftInFront })
        } catch (e: TransferException) {
            fail(e.error)
        } finally {
            limit.cancel()
            if (synchronized(lock) { isLeft && phase == Phase.CLOSED }) scope.cancel()
        }
    }

    private fun save(packet: TransferPacket, kind: TransferKind): TransferCounts = try {
        data.apply(packet, kind).also { synchronized(lock) { phase = Phase.SAVED } }
    } catch (e: TransferException) {
        synchronized(lock) { phase = Phase.OPEN }
        throw e
    }

    private fun endAfter(socket: Socket, timeMs: Long): Job = scope.launch {
        delay(timeMs)
        runCatching { socket.close() }
    }

    private fun show(state: TransferState) = synchronized(lock) {
        if (phase == Phase.OPEN && states.value !is TransferState.Failed) states.value = state
    }

    private fun fail(error: TransferError) {
        synchronized(lock) {
            if (phase != Phase.OPEN || states.value is TransferState.Failed) return
            phase = Phase.CLOSED
            states.value = TransferState.Failed(error)
        }
        closeServer()
        listening?.cancel()
    }

    private fun closeServer() {
        runCatching { synchronized(lock) { server }?.close() }
    }

    private fun end(isInFront: Boolean) {
        Utils.postDelayed(if (isInFront) frontEnd else quietEnd, if (isInFront) 0 else QUIET_END_MS)
    }

    private fun restart() {
        PlaybackPresenter.instance(context).player?.setPlayWhenReady(false)
        Utils.restartTheAppUnsaved(context, 0)
    }

    private fun endQuietly() {
        when {
            PlaybackPresenter.instance(context).isPlaying -> Utils.postDelayed(quietEnd, PLAYING_CHECK_MS)
            Helpers.isAppInForeground() -> restart()
            else -> Runtime.getRuntime().exit(0)
        }
    }

    private companion object {
        const val TAG = "TransferReceiver"
        const val MAX_PARALLEL = 4
        const val BACKLOG = 4
        const val READ_MS = 15_000
        const val HANDSHAKE_MS = 20_000L
        const val TRANSFER_MS = 120_000L
        const val NETWORK_CHECK_MS = 2_000L
        const val QUIET_END_MS = 800L
        const val PLAYING_CHECK_MS = 3_000L
    }
}
