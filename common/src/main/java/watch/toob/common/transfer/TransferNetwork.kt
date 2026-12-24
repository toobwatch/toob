package watch.toob.common.transfer

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import watch.toob.sharedutils.mylogger.Log
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.SecureRandom
import java.util.Collections
import java.util.Locale

internal class TransferPeer(val address: InetAddress, val port: Int, val session: ByteArray) {
    val key: String = session.joinToString("") { "%02x".format(it) }
}

internal class TransferNetwork(context: Context) {
    private class Link(val card: NetworkInterface, val address: InetAddress, val prefix: Int, val broadcast: InetAddress?)

    private val context = context.applicationContext
    private val connectivity = this.context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun isReady(): Boolean = links().isNotEmpty()

    fun addresses(): List<InetAddress> {
        val all = links().map { it.address }
        val old = all.filterIsInstance<Inet4Address>().take(2)
        val new = all.filter { it is Inet6Address && !it.isLinkLocalAddress }.take(1)
        return old + new
    }

    fun isNear(address: InetAddress): Boolean {
        if (address is Inet6Address && address.isLinkLocalAddress) return true
        return links().any { it.address.javaClass == address.javaClass && sharesPrefix(it.address, address, it.prefix) }
    }

    fun connect(address: InetAddress, port: Int, timeoutMs: Int, onOpen: (Socket) -> Unit): Socket {
        if (!isNear(address)) throw TransferException(TransferError.NOT_FOUND)
        val target = InetSocketAddress(address, port)
        val network = networkOf(address)
        if (network != null) {
            val socket = Socket()
            onOpen(socket)
            val isBound = runCatching { network.bindSocket(socket) }.isSuccess
            try {
                if (isBound) {
                    socket.connect(target, timeoutMs)
                    return socket
                }
            } catch (e: IOException) {
                socket.close()
                if (!isVpnActive()) throw e
            }
            socket.close()
        }
        val socket = Socket()
        onOpen(socket)
        try {
            socket.connect(target, timeoutMs)
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        return socket
    }

    suspend fun find(random: SecureRandom, onFound: (TransferPeer) -> Unit) = withMulticast {
        coroutineScope {
            val nonce = ByteArray(NONCE_SIZE).also(random::nextBytes)
            val probe = FIND + nonce
            val searched = links()
            searched.forEach { link ->
                launch(Dispatchers.IO) { search(this, link, probe, nonce, onFound) }
            }
        }
    }

    private fun search(scope: CoroutineScope, link: Link, probe: ByteArray, nonce: ByteArray, onFound: (TransferPeer) -> Unit) {
        val socket = try {
            openSearch(link)
        } catch (e: IOException) {
            Log.e(TAG, "Can't search on %s: %s", link.card.name, e.message)
            return
        }
        socket.use {
            val startedAt = SystemClock.elapsedRealtime()
            val waves = ArrayDeque(WAVES_MS)
            var isSwept = link.address !is Inet4Address
            val buffer = ByteArray(MAX_PACKET)
            while (scope.isActive) {
                val passed = SystemClock.elapsedRealtime() - startedAt
                if (waves.isNotEmpty() && passed >= waves.first()) {
                    waves.removeFirst()
                    targets(link).forEach { send(socket, probe, it) }
                }
                if (!isSwept && passed >= SWEEP_MS) {
                    isSwept = true
                    neighbours(link).forEach { send(socket, probe, it) }
                }
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    read(packet, nonce)?.let(onFound)
                } catch (_: SocketTimeoutException) {
                } catch (_: IOException) {
                    return
                }
            }
        }
    }

    private fun openSearch(link: Link): DatagramSocket {
        val socket = MulticastSocket(null)
        try {
            socket.bind(InetSocketAddress(link.address, 0))
            socket.broadcast = true
            socket.soTimeout = POLL_MS
            runCatching { socket.networkInterface = link.card }
            if (Build.VERSION.SDK_INT >= 22) runCatching { networkOf(link.address)?.bindSocket(socket) }
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        return socket
    }

    private fun send(socket: DatagramSocket, data: ByteArray, address: InetAddress) {
        PORTS.forEach { port -> runCatching { socket.send(DatagramPacket(data, data.size, address, port)) } }
    }

    private fun targets(link: Link): List<InetAddress> = if (link.address is Inet4Address) {
        listOfNotNull(link.broadcast, InetAddress.getByAddress(ByteArray(4) { -1 }), GROUP_4)
    } else {
        listOf(Inet6Address.getByAddress(null, GROUP_6.address, link.card))
    }

    private fun neighbours(link: Link): List<InetAddress> {
        val own = link.address.address
        val last = own[3].toInt() and 0xFF
        return (1..254).filter { it != last }.map { InetAddress.getByAddress(byteArrayOf(own[0], own[1], own[2], it.toByte())) }
    }

    private fun read(packet: DatagramPacket, nonce: ByteArray): TransferPeer? {
        val data = packet.data.copyOfRange(packet.offset, packet.offset + packet.length)
        if (data.size != HERE.size + NONCE_SIZE + TransferTicket.SESSION_SIZE + 2) return null
        if (!data.copyOf(HERE.size).contentEquals(HERE)) return null
        var at = HERE.size
        if (!data.copyOfRange(at, at + NONCE_SIZE).contentEquals(nonce)) return null
        at += NONCE_SIZE
        val session = data.copyOfRange(at, at + TransferTicket.SESSION_SIZE)
        at += TransferTicket.SESSION_SIZE
        val port = (data[at].toInt() and 0xFF) shl 8 or (data[at + 1].toInt() and 0xFF)
        if (port == 0 || !isNear(packet.address)) return null
        return TransferPeer(packet.address, port, session)
    }

    suspend fun answer(session: ByteArray, port: Int) = withMulticast {
        coroutineScope {
            while (isActive) {
                val known = fingerprint()
                val socket = openAnswer()
                if (socket == null) {
                    delay(RETRY_MS)
                    continue
                }
                socket.use { answerOn(this, it, known, session, port) }
                delay(POLL_MS.toLong())
            }
        }
    }

    private fun answerOn(scope: CoroutineScope, socket: MulticastSocket, known: String, session: ByteArray, port: Int) {
        val buffer = ByteArray(MAX_PACKET)
        var checkedAt = SystemClock.elapsedRealtime()
        var windowAt = checkedAt
        var answers = 0
        while (scope.isActive) {
            val now = SystemClock.elapsedRealtime()
            if (now - checkedAt >= RETRY_MS) {
                checkedAt = now
                if (fingerprint() != known) return
            }
            if (now - windowAt >= 1_000) {
                windowAt = now
                answers = 0
            }
            try {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val data = packet.data.copyOfRange(packet.offset, packet.offset + packet.length)
                if (data.size != FIND.size + NONCE_SIZE || !data.copyOf(FIND.size).contentEquals(FIND)) continue
                if (!isNear(packet.address) || answers++ >= MAX_ANSWERS) continue
                val answer = HERE + data.copyOfRange(FIND.size, data.size) + session + byteArrayOf((port ushr 8).toByte(), port.toByte())
                reply(answer, packet.address, packet.port)
            } catch (_: SocketTimeoutException) {
            } catch (_: IOException) {
                return
            }
        }
    }

    private fun reply(data: ByteArray, address: InetAddress, port: Int) {
        runCatching {
            DatagramSocket().use { socket ->
                if (Build.VERSION.SDK_INT >= 22) runCatching { networkOf(address)?.bindSocket(socket) }
                socket.send(DatagramPacket(data, data.size, address, port))
            }
        }
    }

    private fun openAnswer(): MulticastSocket? {
        PORTS.forEach { port ->
            val socket = MulticastSocket(null)
            try {
                socket.reuseAddress = false
                socket.bind(InetSocketAddress(port))
                socket.soTimeout = POLL_MS
                links().distinctBy { it.card.name to it.address.javaClass }.forEach { link ->
                    val group = if (link.address is Inet4Address) GROUP_4 else GROUP_6
                    runCatching { socket.joinGroup(InetSocketAddress(group, port), link.card) }
                }
                return socket
            } catch (e: IOException) {
                socket.close()
                Log.e(TAG, "Can't listen on %s: %s", port, e.message)
            }
        }
        return null
    }

    private suspend fun <T> withMulticast(block: suspend () -> T): T {
        val wifi = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = runCatching {
            wifi?.createMulticastLock(TAG)?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()
        try {
            return block()
        } finally {
            runCatching { lock?.release() }
        }
    }

    fun fingerprint(): String = links().joinToString { "${it.card.name}/${it.address.hostAddress}" }

    private fun links(): List<Link> {
        val cards = runCatching { Collections.list(NetworkInterface.getNetworkInterfaces()) }.getOrNull().orEmpty()
        return cards.filter(::isHome).flatMap { card ->
            card.interfaceAddresses.mapNotNull { entry ->
                val address = entry.address ?: return@mapNotNull null
                if (address.isLoopbackAddress || address.isAnyLocalAddress || address.isMulticastAddress) return@mapNotNull null
                val prefix = entry.networkPrefixLength.toInt()
                if (address is Inet4Address) {
                    if (prefix > MAX_PREFIX_4 || address.isLinkLocalAddress) return@mapNotNull null
                    Link(card, address, if (prefix < MIN_PREFIX_4) DEFAULT_PREFIX_4 else prefix, entry.broadcast)
                } else {
                    Link(card, address, DEFAULT_PREFIX_6, null)
                }
            }
        }
    }

    private fun isHome(card: NetworkInterface): Boolean = runCatching {
        val name = card.name.lowercase(Locale.ROOT)
        card.isUp && !card.isLoopback && !card.isPointToPoint && OTHER_CARDS.none(name::startsWith)
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun networkOf(address: InetAddress): Network? = runCatching {
        connectivity?.allNetworks?.firstOrNull { network ->
            val abilities = connectivity.getNetworkCapabilities(network)
            val links = connectivity.getLinkProperties(network)
            abilities != null && links != null && !abilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                !abilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) && matches(links.interfaceName, address, links.linkAddresses.map { it.address to it.prefixLength })
        }
    }.getOrNull()

    private fun matches(card: String?, address: InetAddress, own: List<Pair<InetAddress, Int>>): Boolean {
        if (address is Inet6Address && address.isLinkLocalAddress) return address.scopedInterface?.name == card
        return own.any { (known, prefix) -> known.javaClass == address.javaClass && sharesPrefix(known, address, prefix) }
    }

    @Suppress("DEPRECATION")
    private fun isVpnActive(): Boolean = runCatching {
        connectivity?.allNetworks?.any { connectivity.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
    }.getOrNull() == true

    private fun sharesPrefix(first: InetAddress, second: InetAddress, prefix: Int): Boolean {
        val a = first.address
        val b = second.address
        if (a.size != b.size) return false
        for (bit in 0 until minOf(prefix, a.size * 8)) {
            val mask = 0x80 ushr (bit % 8)
            if (a[bit / 8].toInt() and mask != b[bit / 8].toInt() and mask) return false
        }
        return true
    }

    private companion object {
        const val TAG = "TransferNetwork"
        const val NONCE_SIZE = 8
        const val MAX_PACKET = 128
        const val MAX_ANSWERS = 30
        const val POLL_MS = 250
        const val RETRY_MS = 2_000L
        const val SWEEP_MS = 1_800L
        const val MIN_PREFIX_4 = 8
        const val MAX_PREFIX_4 = 30
        const val DEFAULT_PREFIX_4 = 24
        const val DEFAULT_PREFIX_6 = 64
        val WAVES_MS = listOf(0L, 400L, 1_200L, 2_500L, 4_500L, 7_000L, 10_000L)
        val PORTS = intArrayOf(47_853, 47_854, 47_855)
        val FIND = "TOOB-FIND-1".toByteArray()
        val HERE = "TOOB-HERE-1".toByteArray()
        val GROUP_4: InetAddress = InetAddress.getByAddress(byteArrayOf(239.toByte(), 255.toByte(), 84, 66))
        val GROUP_6: InetAddress = InetAddress.getByAddress(ByteArray(16).also {
            it[0] = 0xFF.toByte()
            it[1] = 2
            it[14] = 84
            it[15] = 66
        })
        val OTHER_CARDS = listOf("tun", "tap", "ppp", "rmnet", "r_rmnet", "ccmni", "pdp", "wwan", "dummy", "ipsec", "clat", "v4-", "radio", "wg", "lo")
    }
}
