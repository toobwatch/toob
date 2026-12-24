package watch.toob.common.transfer

import java.io.EOFException
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

internal class TransferTicket(random: SecureRandom, private val now: () -> Long, private val validMs: Long = VALID_MS) {
    val session = ByteArray(SESSION_SIZE).also(random::nextBytes)
    val code: String = String.format(java.util.Locale.ROOT, "%0${CODE_SIZE}d", random.nextInt(CODE_COUNT))
    val secret = ByteArray(SECRET_SIZE).also(random::nextBytes)
    private val startedAt = now()
    private val lock = Any()
    private var failures = 0
    private var isUsed = false
    private var isClosed = false

    val leftMs: Long get() = (validMs - (now() - startedAt)).coerceIn(0, validMs)
    val hasFailed: Boolean get() = synchronized(lock) { failures >= MAX_FAILURES }

    fun checkOpen() = synchronized(lock) { checkOpenLocked() }

    fun claim(expected: ByteArray, proof: ByteArray) = synchronized(lock) {
        checkOpenLocked()
        if (!TransferSrp.isSame(expected, proof)) {
            failures++
            throw TransferException(if (failures >= MAX_FAILURES) TransferError.TOO_MANY else TransferError.WRONG_CODE)
        }
        isUsed = true
    }

    fun close(): Boolean = synchronized(lock) {
        isClosed = true
        !isUsed
    }

    private fun checkOpenLocked() {
        when {
            isUsed -> throw TransferException(TransferError.BUSY)
            failures >= MAX_FAILURES -> throw TransferException(TransferError.TOO_MANY)
            isClosed || now() - startedAt >= validMs -> throw TransferException(TransferError.EXPIRED)
        }
    }

    companion object {
        const val SESSION_SIZE = 8
        const val SECRET_SIZE = 16
        const val CODE_SIZE = 6
        const val MAX_FAILURES = 5
        const val VALID_MS = 5 * 60_000L
        private const val CODE_COUNT = 1_000_000
    }
}

internal class TransferSecret private constructor(val mode: Int, val bytes: ByteArray) {
    companion object {
        const val CODE = 1
        const val LINK = 2

        fun code(code: String) = TransferSecret(CODE, code.toByteArray())

        fun link(secret: ByteArray) = TransferSecret(LINK, secret)
    }
}

internal object TransferProtocol {
    private const val VERSION = 1
    private const val HELLO = 1
    private const val CHALLENGE = 2
    private const val PROOF = 3
    private const val ACCEPTED = 4
    private const val REFUSED = 5

    private const val DEVICE = 1
    private const val SIZES = 2
    private const val DATA = 3
    private const val DONE = 4
    private const val SAVED = 5
    private const val FAILED = 6

    private const val MAX_HANDSHAKE = 1024

    interface Progress {
        fun onDevice(device: TransferDevice) {}
        fun onProgress(sentBytes: Long, allBytes: Long, finished: Set<TransferSection>) {}
    }

    fun openAsSender(wire: TransferWire, random: SecureRandom, session: ByteArray, secret: TransferSecret): TransferChannel = guarded {
        val agreement = TransferSrp.Sender(random, secret.mode, session, secret.bytes)
        wire.write(HELLO, byteArrayOf(VERSION.toByte(), secret.mode.toByte()) + session + agreement.public)
        val challenge = wire.expect(CHALLENGE, TransferSrp.SALT_SIZE + TransferSrp.SIZE)
        val keys = agreement.agree(challenge.copyOf(TransferSrp.SALT_SIZE), challenge.copyOfRange(TransferSrp.SALT_SIZE, challenge.size))
        wire.write(PROOF, keys.senderProof)
        val proof = wire.expect(ACCEPTED, TransferSrp.PROOF_SIZE)
        if (!TransferSrp.isSame(keys.receiverProof, proof)) throw TransferException(TransferError.WRONG_CODE)
        TransferChannel(wire, keys.senderKey, keys.receiverKey)
    }

    fun openAsReceiver(wire: TransferWire, random: SecureRandom, ticket: TransferTicket): TransferChannel = guarded {
        try {
            val hello = wire.read(MAX_HANDSHAKE)
            if (hello.type != HELLO || hello.data.isEmpty()) throw TransferException(TransferError.BROKEN)
            if (hello.data[0].toInt() != VERSION) throw TransferException(TransferError.VERSION)
            val keyStart = 2 + TransferTicket.SESSION_SIZE
            if (hello.data.size != keyStart + TransferSrp.SIZE) throw TransferException(TransferError.BROKEN)
            if (!hello.data.copyOfRange(2, keyStart).contentEquals(ticket.session)) throw TransferException(TransferError.OTHER_SESSION)
            val secret = when (hello.data[1].toInt()) {
                TransferSecret.CODE -> TransferSecret.code(ticket.code)
                TransferSecret.LINK -> TransferSecret.link(ticket.secret)
                else -> throw TransferException(TransferError.BROKEN)
            }
            ticket.checkOpen()
            val agreement = TransferSrp.Receiver(random, secret.mode, ticket.session, secret.bytes)
            val keys = agreement.agree(hello.data.copyOfRange(keyStart, hello.data.size))
            wire.write(CHALLENGE, agreement.salt + agreement.public)
            val proof = wire.expect(PROOF, TransferSrp.PROOF_SIZE)
            ticket.claim(keys.senderProof, proof)
            wire.write(ACCEPTED, keys.receiverProof)
            TransferChannel(wire, keys.receiverKey, keys.senderKey)
        } catch (e: TransferException) {
            runCatching { wire.write(REFUSED, byteArrayOf(e.error.id.toByte())) }
            throw e
        }
    }

    fun send(channel: TransferChannel, device: TransferDevice, packet: TransferPacket, progress: Progress): TransferCounts = guarded {
        channel.send(DEVICE, device.toBytes())
        progress.onDevice(TransferDevice.fromBytes(channel.expect(DEVICE)))
        val sections = TransferSection.entries.associateWith(packet::toBytes)
        val all = sections.values.sumOf { it.size.toLong() }
        channel.send(SIZES, sizes(sections.mapValues { it.value.size }))
        val finished = LinkedHashSet<TransferSection>()
        val digest = MessageDigest.getInstance("SHA-256")
        var sent = 0L
        sections.forEach { (section, bytes) ->
            digest.update(bytes)
            var at = 0
            while (at < bytes.size) {
                val end = minOf(at + CHUNK, bytes.size)
                channel.send(DATA, byteArrayOf(section.id.toByte()) + bytes.copyOfRange(at, end))
                sent += end - at
                at = end
                if (at < bytes.size) progress.onProgress(sent, all, finished.toSet())
            }
            finished.add(section)
            progress.onProgress(sent, all, finished.toSet())
        }
        channel.send(DONE, digest.digest())
        TransferCounts.fromBytes(channel.expect(SAVED))
    }

    fun receive(channel: TransferChannel, device: TransferDevice, progress: Progress, save: (TransferPacket) -> TransferCounts): TransferCounts = guarded {
        channel.send(DEVICE, device.toBytes())
        progress.onDevice(TransferDevice.fromBytes(channel.expect(DEVICE)))
        val sizes = readSizes(channel.expect(SIZES))
        val all = sizes.values.sumOf { it.toLong() }
        val received = sizes.mapValues { ByteArray(it.value) }
        val filled = HashMap<TransferSection, Int>()
        val finished = LinkedHashSet<TransferSection>()
        var got = 0L
        TransferSection.entries.forEach { section ->
            val target = received.getValue(section)
            while (filled.getOrElse(section) { 0 } < target.size) {
                val part = channel.expect(DATA)
                val at = filled.getOrElse(section) { 0 }
                if (part.size < 2 || part[0].toInt() != section.id || at + part.size - 1 > target.size) throw TransferException(TransferError.BROKEN)
                part.copyInto(target, at, 1)
                filled[section] = at + part.size - 1
                got += part.size - 1
                if (at + part.size - 1 < target.size) progress.onProgress(got, all, finished.toSet())
            }
            finished.add(section)
            progress.onProgress(got, all, finished.toSet())
        }
        val digest = MessageDigest.getInstance("SHA-256")
        TransferSection.entries.forEach { digest.update(received.getValue(it)) }
        if (!TransferSrp.isSame(digest.digest(), channel.expect(DONE))) throw TransferException(TransferError.BROKEN)
        val counts = try {
            save(TransferPacket.fromBytes(received))
        } catch (e: TransferException) {
            runCatching { channel.send(FAILED, byteArrayOf(e.error.id.toByte())) }
            throw e
        }
        runCatching { channel.send(SAVED, counts.toBytes()) }
        counts
    }

    fun cancel(channel: TransferChannel) {
        runCatching { channel.send(FAILED, byteArrayOf(TransferError.CANCELLED.id.toByte())) }
    }

    private fun sizes(sizes: Map<TransferSection, Int>): ByteArray {
        val bytes = ByteArray(sizes.size * 4)
        TransferSection.entries.forEachIndexed { index, section ->
            val size = sizes.getValue(section)
            for (at in 0 until 4) bytes[index * 4 + at] = (size ushr (24 - at * 8)).toByte()
        }
        return bytes
    }

    private fun readSizes(bytes: ByteArray): Map<TransferSection, Int> {
        val sections = TransferSection.entries
        if (bytes.size != sections.size * 4) throw TransferException(TransferError.BROKEN)
        return sections.withIndex().associate { (index, section) ->
            var size = 0
            for (at in 0 until 4) size = size shl 8 or (bytes[index * 4 + at].toInt() and 0xFF)
            if (size < 0 || size > TransferPacket.MAX_SECTION) throw TransferException(TransferError.TOO_LARGE)
            section to size
        }
    }

    private fun TransferWire.expect(type: Int, size: Int): ByteArray {
        val frame = read(MAX_HANDSHAKE)
        if (frame.type == REFUSED && frame.data.size == 1) throw TransferException(TransferError.of(frame.data[0].toInt()))
        if (frame.type != type || frame.data.size != size) throw TransferException(TransferError.BROKEN)
        return frame.data
    }

    private fun TransferChannel.expect(type: Int): ByteArray {
        val frame = receive()
        if (frame.type == FAILED && frame.data.size == 1) throw TransferException(TransferError.of(frame.data[0].toInt()))
        if (frame.type != type) throw TransferException(TransferError.BROKEN)
        return frame.data
    }

    private inline fun <T> guarded(block: () -> T): T = try {
        block()
    } catch (e: TransferException) {
        throw e
    } catch (e: EOFException) {
        throw TransferException(TransferError.LOST, e)
    } catch (e: IOException) {
        throw TransferException(TransferError.LOST, e)
    } catch (e: RuntimeException) {
        throw TransferException(TransferError.BROKEN, e)
    }

    private const val CHUNK = TransferChannel.MAX_DATA - 1
}
