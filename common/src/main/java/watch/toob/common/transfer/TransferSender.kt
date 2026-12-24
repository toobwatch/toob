package watch.toob.common.transfer

import android.content.Context
import android.os.SystemClock
import android.system.ErrnoException
import android.system.OsConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import watch.toob.sharedutils.mylogger.Log
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.security.SecureRandom

class TransferSender(context: Context) {
    private val context = context.applicationContext
    private val network = TransferNetwork(this.context)
    private val data = TransferData(this.context)
    private val random = SecureRandom()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val states = MutableStateFlow<TransferState>(TransferState.Searching)
    private val lock = Any()
    private var isClosed = false
    private var isTurnedAway = false
    private var socket: Socket? = null
    private var channel: TransferChannel? = null

    val state: StateFlow<TransferState> = states
    val self: TransferDevice by lazy(data::device)

    fun send(code: String) = begin { packet -> sendByCode(code, packet) }

    fun send(link: TransferLink) = begin { packet -> sendByLink(link, packet) }

    fun close() {
        val open: TransferChannel?
        val used: Socket?
        synchronized(lock) {
            if (isClosed) return
            isClosed = true
            open = channel.takeIf { states.value is TransferState.Running }
            used = socket
        }
        Thread({
            open?.let(TransferProtocol::cancel)
            runCatching { used?.close() }
            scope.cancel()
        }, "toob-transfer-end").start()
    }

    private fun begin(block: suspend (Deferred<TransferPacket>) -> Unit) {
        scope.launch {
            try {
                if (!network.isReady()) throw TransferException(TransferError.NO_WIFI)
                block(scope.async { data.collect() })
            } catch (e: TransferException) {
                fail(e.error)
            } catch (e: IOException) {
                fail(TransferError.LOST)
            } catch (e: RuntimeException) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "Can't send: %s", e.message)
                fail(TransferError.LOST)
            }
        }
    }

    private suspend fun sendByCode(code: String, packet: Deferred<TransferPacket>) {
        val secret = TransferSecret.code(code)
        val refusal = search { peers -> tryAll(peers, code, secret, packet) }
        if (refusal != null) throw TransferException(refusal)
    }

    private suspend fun tryAll(peers: Channel<TransferPeer>, code: String, secret: TransferSecret, packet: Deferred<TransferPacket>): TransferError? {
        val tries = HashMap<String, Int>()
        var refusal: TransferError? = null
        var endsAt = SystemClock.elapsedRealtime() + SEARCH_MS
        while (true) {
            val peer = next(peers, endsAt) ?: return refusal ?: TransferError.NOT_FOUND
            val attempts = tries[peer.key] ?: 0
            if (attempts >= MAX_TRIES || attempts == 0 && tries.size >= MAX_DEVICES) continue
            val error = if (isRefused(peer.key, code)) TransferError.WRONG_CODE else attempt(peer.address, peer.port, peer.session, secret, packet)
            if (error == null) return null
            val isLost = error == TransferError.LOST || error == TransferError.NOT_FOUND
            tries[peer.key] = if (isLost) attempts + 1 else MAX_TRIES
            if (isLost) continue
            if (error == TransferError.WRONG_CODE || error == TransferError.TOO_MANY) refuse(peer.key, code)
            if (refusal == null || rank(error) < rank(refusal)) refusal = error
            endsAt = minOf(endsAt, SystemClock.elapsedRealtime() + OTHERS_MS)
        }
    }

    private suspend fun next(peers: Channel<TransferPeer>, endsAt: Long): TransferPeer? {
        val left = endsAt - SystemClock.elapsedRealtime()
        return if (left > 0) withTimeoutOrNull(left) { peers.receive() } else null
    }

    private suspend fun sendByLink(link: TransferLink, packet: Deferred<TransferPacket>) {
        val secret = TransferSecret.link(link.secret)
        link.addresses.filter(network::isNear).forEach { address ->
            val error = attempt(address, link.port, link.session, secret, packet) ?: return
            if (error != TransferError.LOST && error != TransferError.NOT_FOUND) throw TransferException(forLink(error))
        }
        val key = TransferPeer(InetAddress.getLoopbackAddress(), 0, link.session).key
        val isSent = search { peers ->
            val endsAt = SystemClock.elapsedRealtime() + if (isTurnedAway) OTHERS_MS else LINK_SEARCH_MS
            var tries = 0
            while (tries < MAX_TRIES) {
                val peer = next(peers, endsAt) ?: break
                if (peer.key != key) {
                    if (peer.address in link.addresses) isTurnedAway = true
                    continue
                }
                tries++
                val error = attempt(peer.address, peer.port, peer.session, secret, packet) ?: return@search true
                if (error != TransferError.LOST && error != TransferError.NOT_FOUND) throw TransferException(forLink(error))
            }
            false
        }
        if (!isSent) throw TransferException(if (isTurnedAway) TransferError.EXPIRED else TransferError.NOT_FOUND)
    }

    private fun rank(error: TransferError): Int = RANKS.indexOf(error).let { if (it < 0) RANKS.size else it }

    private fun forLink(error: TransferError): TransferError =
        if (error == TransferError.WRONG_CODE || error == TransferError.OTHER_SESSION || error == TransferError.TOO_MANY) TransferError.EXPIRED else error

    private suspend fun <T> search(block: suspend (Channel<TransferPeer>) -> T): T {
        val peers = Channel<TransferPeer>(MAX_FOUND)
        val job: Job = scope.launch { network.find(random) { peers.trySend(it) } }
        try {
            return block(peers)
        } finally {
            job.cancel()
        }
    }

    private suspend fun attempt(address: InetAddress, port: Int, session: ByteArray, secret: TransferSecret, packet: Deferred<TransferPacket>): TransferError? {
        val ready = packet.await()
        var limit: Job? = null
        try {
            val opened = network.connect(address, port, CONNECT_MS, ::use)
            opened.soTimeout = READ_MS
            opened.tcpNoDelay = true
            limit = endAfter(opened, HANDSHAKE_MS)
            val channel = TransferProtocol.openAsSender(TransferWire(opened.getInputStream(), opened.getOutputStream()), random, session, secret)
            limit.cancel()
            limit = endAfter(opened, TRANSFER_MS)
            synchronized(lock) {
                if (isClosed) throw TransferException(TransferError.CANCELLED)
                this.channel = channel
                states.value = TransferState.Running(null, 0f, emptySet())
            }
            transfer(opened, channel, ready)
            return null
        } catch (e: TransferException) {
            return e.error
        } catch (e: IOException) {
            if (isRefusal(e)) isTurnedAway = true
            return TransferError.LOST
        } finally {
            limit?.cancel()
            runCatching { synchronized(lock) { socket }?.close() }
        }
    }

    private fun transfer(socket: Socket, channel: TransferChannel, packet: TransferPacket) {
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
            socket.soTimeout = SAVE_MS
            show(TransferState.Done(TransferProtocol.send(channel, self, packet, progress), other))
        } catch (e: TransferException) {
            fail(e.error)
        }
    }

    private fun isRefusal(error: IOException): Boolean =
        generateSequence<Throwable>(error) { it.cause }.take(MAX_CAUSES).any { it is ErrnoException && it.errno == OsConstants.ECONNREFUSED }

    private fun use(opened: Socket) {
        val isLate = synchronized(lock) {
            socket = opened
            isClosed
        }
        if (isLate) {
            opened.close()
            throw TransferException(TransferError.CANCELLED)
        }
    }

    private fun endAfter(socket: Socket, timeMs: Long): Job = scope.launch {
        delay(timeMs)
        runCatching { socket.close() }
    }

    private fun show(state: TransferState) = synchronized(lock) {
        if (!isClosed && states.value !is TransferState.Failed && states.value !is TransferState.Done) states.value = state
    }

    private fun fail(error: TransferError) = show(TransferState.Failed(error))

    private companion object {
        const val TAG = "TransferSender"
        const val SEARCH_MS = 13_000L
        const val LINK_SEARCH_MS = 8_000L
        const val OTHERS_MS = 3_000L
        const val CONNECT_MS = 4_000
        const val READ_MS = 15_000
        const val SAVE_MS = 60_000
        const val HANDSHAKE_MS = 20_000L
        const val TRANSFER_MS = 150_000L
        const val MAX_DEVICES = 6
        const val MAX_TRIES = 2
        const val MAX_CAUSES = 5
        const val MAX_FOUND = 64
        const val MAX_REFUSED = 200
        val RANKS = listOf(TransferError.WRONG_CODE, TransferError.TOO_MANY, TransferError.VERSION, TransferError.BUSY, TransferError.EXPIRED)
        private val refused = LinkedHashSet<String>()

        fun isRefused(key: String, code: String): Boolean = synchronized(refused) { "$key/$code" in refused }

        fun refuse(key: String, code: String) = synchronized(refused) {
            refused.add("$key/$code")
            if (refused.size > MAX_REFUSED) refused.remove(refused.first())
        }
    }
}
