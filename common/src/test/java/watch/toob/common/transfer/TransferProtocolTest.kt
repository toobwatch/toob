package watch.toob.common.transfer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class TransferProtocolTest {
    private val random = SecureRandom()
    private val tv = TransferDevice(TransferKind.TV, "Wohnzimmer")
    private val phone = TransferDevice(TransferKind.PHONE, "Handy \uD83D\uDCF1")
    private val quiet = object : TransferProtocol.Progress {}

    private fun ticket(now: () -> Long = { 0L }) = TransferTicket(random, now)

    private fun otherCode(ticket: TransferTicket) = if (ticket.code == "123456") "654321" else "123456"

    private fun packet(videos: Int = 300) = TransferPacket(
        settings = mapOf("general_data#15" to "true", "main_ui_data#17" to "1%AR%2", "app_language" to "de"),
        subscriptions = List(9) { TransferChannelEntry("UC%022d".format(it), "Kanal ä ö ü $it", if (it == 0) null else "https://yt3.ggpht.com/$it") },
        favorites = List(7) { TransferFavorite(3, "Liste $it", null, "PL$it", null, null, "https://i.ytimg.com/$it", "12") },
        history = List(videos) {
            TransferVideo("video$it", "Titel $it ".repeat(20), "Kanal", null, null, "https://i.ytimg.com/vi/$it.jpg", it * 1_000L, 600_000L, 1_700_000_000_000L + it, false, it % 2 == 0, false)
        },
    )

    private class Result(val sender: Result2<TransferCounts>, val receiver: Result2<TransferCounts>, val saved: TransferPacket?)

    private class Result2<T>(val value: T?, val error: TransferError?)

    private fun run(
        ticket: TransferTicket,
        secret: TransferSecret,
        session: ByteArray = ticket.session,
        packet: TransferPacket = packet(),
        senderOutput: (OutputStream) -> OutputStream = { it },
        receiverOutput: (OutputStream) -> OutputStream = { it },
        progress: TransferProtocol.Progress = quiet,
        failSaving: Boolean = false,
    ): Result {
        val threads = Executors.newFixedThreadPool(2)
        var saved: TransferPacket? = null
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val receiver = threads.submit(Callable {
                server.accept().use { socket ->
                    socket.soTimeout = 5_000
                    val channel = TransferProtocol.openAsReceiver(TransferWire(socket.getInputStream(), receiverOutput(socket.getOutputStream())), random, ticket)
                    TransferProtocol.receive(channel, tv, quiet) {
                        if (failSaving) throw TransferException(TransferError.NOT_SAVED)
                        saved = it
                        it.counts
                    }
                }
            })
            val sender = threads.submit(Callable {
                Socket(server.inetAddress, server.localPort).use { socket ->
                    socket.soTimeout = 5_000
                    val channel = TransferProtocol.openAsSender(TransferWire(socket.getInputStream(), senderOutput(socket.getOutputStream())), random, session, secret)
                    TransferProtocol.send(channel, phone, packet, progress)
                }
            })
            fun <T> result(call: java.util.concurrent.Future<T>): Result2<T> = try {
                Result2(call.get(30, TimeUnit.SECONDS), null)
            } catch (e: ExecutionException) {
                Result2(null, (e.cause as? TransferException ?: throw e).error)
            }
            return Result(result(sender), result(receiver), saved).also { threads.shutdownNow() }
        }
    }

    private class Recorder(target: OutputStream, private val log: ByteArrayOutputStream) : FilterOutputStream(target) {
        override fun write(data: ByteArray, offset: Int, length: Int) {
            log.write(data, offset, length)
            out.write(data, offset, length)
        }
    }

    private class Changer(target: OutputStream, private val frame: Int, private val cut: Boolean = false) : FilterOutputStream(target) {
        private var count = 0

        override fun write(data: ByteArray, offset: Int, length: Int) {
            if (count++ != frame) {
                out.write(data, offset, length)
                return
            }
            if (cut) {
                out.write(data, offset, length / 2)
                out.flush()
                out.close()
                throw IOException("cut")
            }
            val changed = data.copyOfRange(offset, offset + length)
            changed[changed.size - 20] = (changed[changed.size - 20].toInt() xor 1).toByte()
            out.write(changed)
        }
    }

    @Test
    fun groupIsTheKnownSafePrime() {
        assertEquals(2048, TransferSrp.prime.bitLength())
        assertTrue(TransferSrp.prime.isProbablePrime(40))
        assertTrue(TransferSrp.prime.shiftRight(1).isProbablePrime(40))
    }

    @Test
    fun rightCodeMovesEverything() {
        val steps = ArrayList<Set<TransferSection>>()
        var device: TransferDevice? = null
        val progress = object : TransferProtocol.Progress {
            override fun onDevice(found: TransferDevice) {
                device = found
            }

            override fun onProgress(sentBytes: Long, allBytes: Long, finished: Set<TransferSection>) {
                assertTrue(sentBytes in 0..allBytes)
                steps.add(finished)
            }
        }
        val ticket = ticket()
        val result = run(ticket, TransferSecret.code(ticket.code), progress = progress)
        assertEquals(packet(), result.saved)
        assertEquals(TransferCounts(9, 7, 300), result.sender.value)
        assertEquals(TransferCounts(9, 7, 300), result.receiver.value)
        assertEquals(tv, device)
        assertEquals(TransferSection.entries.toSet(), steps.last())
    }

    @Test
    fun linkSecretWorksToo() {
        val ticket = ticket()
        assertEquals(packet(), run(ticket, TransferSecret.link(ticket.secret)).saved)
        val other = ticket()
        val result = run(other, TransferSecret.link(ByteArray(TransferTicket.SECRET_SIZE)))
        assertEquals(TransferError.WRONG_CODE, result.sender.error)
        assertNull(result.saved)
    }

    @Test
    fun codeIsUsedUpAfterOneTransfer() {
        val ticket = ticket()
        assertNotNull(run(ticket, TransferSecret.code(ticket.code)).saved)
        val again = run(ticket, TransferSecret.code(ticket.code))
        assertEquals(TransferError.BUSY, again.sender.error)
        assertNull(again.saved)
    }

    @Test
    fun wrongCodeIsRefusedAndEndsAfterFiveTries() {
        val ticket = ticket()
        repeat(TransferTicket.MAX_FAILURES) { index ->
            val result = run(ticket, TransferSecret.code(otherCode(ticket)))
            val expected = if (index == TransferTicket.MAX_FAILURES - 1) TransferError.TOO_MANY else TransferError.WRONG_CODE
            assertEquals(expected, result.sender.error)
            assertEquals(expected, result.receiver.error)
            assertNull(result.saved)
        }
        assertTrue(ticket.hasFailed)
        assertEquals(TransferError.TOO_MANY, run(ticket, TransferSecret.code(ticket.code)).sender.error)
    }

    @Test
    fun otherDeviceIsNotDisturbed() {
        val ticket = ticket()
        repeat(TransferTicket.MAX_FAILURES + 1) {
            val result = run(ticket, TransferSecret.code(otherCode(ticket)), session = ByteArray(TransferTicket.SESSION_SIZE))
            assertEquals(TransferError.OTHER_SESSION, result.sender.error)
        }
        assertFalse(ticket.hasFailed)
        assertNotNull(run(ticket, TransferSecret.code(ticket.code)).saved)
    }

    @Test
    fun codeExpires() {
        var now = 0L
        val ticket = ticket { now }
        now = TransferTicket.VALID_MS
        assertEquals(0L, ticket.leftMs)
        assertEquals(TransferError.EXPIRED, run(ticket, TransferSecret.code(ticket.code)).sender.error)
    }

    @Test
    fun closedTicketRefuses() {
        val ticket = ticket()
        assertTrue(ticket.close())
        assertEquals(TransferError.EXPIRED, run(ticket, TransferSecret.code(ticket.code)).sender.error)
    }

    @Test
    fun changedDataIsRefused() {
        for (frame in 0..6) {
            val ticket = ticket()
            val result = run(ticket, TransferSecret.code(ticket.code), senderOutput = { Changer(it, frame) })
            assertNull("frame $frame", result.saved)
            assertNotNull("frame $frame", result.receiver.error)
            assertNotNull("frame $frame", result.sender.error)
        }
        for (frame in 0..2) {
            val ticket = ticket()
            val result = run(ticket, TransferSecret.code(ticket.code), receiverOutput = { Changer(it, frame) })
            assertNull("frame $frame", result.saved)
            assertNotNull("frame $frame", result.sender.error)
        }
    }

    @Test
    fun brokenConnectionSavesNothing() {
        for (frame in 0..7) {
            val ticket = ticket()
            val result = run(ticket, TransferSecret.code(ticket.code), senderOutput = { Changer(it, frame, cut = true) })
            assertNull("frame $frame", result.saved)
            assertEquals("frame $frame", TransferError.LOST, result.receiver.error)
        }
    }

    @Test
    fun cancelReachesTheOtherSide() {
        val keys = ByteArray(32) { 1 } to ByteArray(32) { 2 }
        val log = ByteArrayOutputStream()
        TransferProtocol.cancel(TransferChannel(TransferWire(ByteArrayInputStream(ByteArray(0)), log), keys.first, keys.second))
        val receiver = TransferChannel(TransferWire(ByteArrayInputStream(log.toByteArray()), ByteArrayOutputStream()), keys.second, keys.first)
        assertEquals(TransferError.CANCELLED, errorOf { TransferProtocol.receive(receiver, tv, quiet) { it.counts } })
    }

    @Test
    fun failedSavingIsReported() {
        val ticket = ticket()
        val result = run(ticket, TransferSecret.code(ticket.code), failSaving = true)
        assertEquals(TransferError.NOT_SAVED, result.sender.error)
        assertEquals(TransferError.NOT_SAVED, result.receiver.error)
    }

    @Test
    fun repeatedAndSwappedRecordsAreRefused() {
        val key = ByteArray(32) { 7 }
        val back = ByteArray(32) { 8 }
        val log = ByteArrayOutputStream()
        val sender = TransferChannel(TransferWire(ByteArrayInputStream(ByteArray(0)), log), key, back)
        sender.send(1, byteArrayOf(1))
        val first = log.toByteArray()
        sender.send(1, byteArrayOf(2))
        val second = log.toByteArray().copyOfRange(first.size, log.size())

        fun reader(bytes: ByteArray, receiveKey: ByteArray = key) = TransferChannel(TransferWire(ByteArrayInputStream(bytes), ByteArrayOutputStream()), back, receiveKey)

        reader(first + second).run {
            assertArrayEquals(byteArrayOf(1), receive().data)
            assertArrayEquals(byteArrayOf(2), receive().data)
        }
        assertEquals(TransferError.BROKEN, errorOf { reader(first + first).run { receive(); receive() } })
        assertEquals(TransferError.BROKEN, errorOf { reader(second + first).receive() })
        assertEquals(TransferError.BROKEN, errorOf { reader(first, back).receive() })
    }

    @Test
    fun badPublicNumbersAreRefused() {
        val session = ByteArray(TransferTicket.SESSION_SIZE)
        val secret = "123456".toByteArray()

        fun bytes(value: BigInteger) = value.toByteArray().let { raw ->
            ByteArray(TransferSrp.SIZE).also { target ->
                val start = maxOf(raw.size - TransferSrp.SIZE, 0)
                raw.copyInto(target, TransferSrp.SIZE - (raw.size - start), start)
            }
        }

        val bad = listOf(BigInteger.ZERO, TransferSrp.prime, TransferSrp.prime.add(BigInteger.ONE)).map(::bytes) + listOf(ByteArray(0), ByteArray(10) { 1 })
        bad.forEach { value ->
            assertEquals(TransferError.BROKEN, errorOf { TransferSrp.Receiver(random, 1, session, secret).agree(value) })
            assertEquals(TransferError.BROKEN, errorOf { TransferSrp.Sender(random, 1, session, secret).agree(ByteArray(16), value) })
        }
    }

    @Test
    fun bothSidesAgreeOnlyWithTheSameSecret() {
        val session = ByteArray(TransferTicket.SESSION_SIZE) { 3 }

        fun keys(mode: Int, sent: String, known: String): Pair<TransferSrp.Keys, TransferSrp.Keys> {
            val receiver = TransferSrp.Receiver(random, 1, session, known.toByteArray())
            val sender = TransferSrp.Sender(random, mode, session, sent.toByteArray())
            return sender.agree(receiver.salt, receiver.public) to receiver.agree(sender.public)
        }

        keys(1, "482913", "482913").let { (sender, receiver) ->
            assertArrayEquals(sender.senderKey, receiver.senderKey)
            assertArrayEquals(sender.receiverKey, receiver.receiverKey)
            assertArrayEquals(sender.senderProof, receiver.senderProof)
            assertArrayEquals(sender.receiverProof, receiver.receiverProof)
            assertFalse(sender.senderKey.contentEquals(sender.receiverKey))
        }
        listOf(keys(1, "482914", "482913"), keys(2, "482913", "482913")).forEach { (sender, receiver) ->
            assertFalse(sender.senderKey.contentEquals(receiver.senderKey))
            assertFalse(sender.senderProof.contentEquals(receiver.senderProof))
        }
    }

    @Test
    fun codeAndContentNeverTravelInTheOpen() {
        val ticket = ticket()
        val log = ByteArrayOutputStream()
        run(ticket, TransferSecret.code(ticket.code), senderOutput = { Recorder(it, log) })
        val text = String(log.toByteArray(), Charsets.ISO_8859_1)
        assertFalse(text.contains(ticket.code))
        assertFalse(text.contains("general_data"))
        assertFalse(text.contains("Titel"))
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(ticket.code.toByteArray())
        assertFalse(text.contains(String(hash, Charsets.ISO_8859_1)))
    }

    @Test
    fun packetRefusesUnexpectedContent() {
        val good = TransferSection.entries.associateWith(packet()::toBytes)
        assertEquals(packet(), TransferPacket.fromBytes(good))
        assertEquals(TransferError.BROKEN, errorOf { TransferPacket.fromBytes(good - TransferSection.HISTORY) })
        TransferSection.entries.forEach { section ->
            val bytes = good.getValue(section)
            assertEquals(TransferError.BROKEN, errorOf { TransferPacket.fromBytes(good + (section to bytes.copyOf(bytes.size - 1))) })
            assertEquals(TransferError.BROKEN, errorOf { TransferPacket.fromBytes(good + (section to bytes + 0)) })
            assertEquals(TransferError.BROKEN, errorOf { TransferPacket.fromBytes(good + (section to ByteArray(4) { 0x7F })) })
        }

        fun broken(packet: TransferPacket) = errorOf { TransferPacket.fromBytes(TransferSection.entries.associateWith(packet::toBytes)) }

        assertEquals(TransferError.BROKEN, broken(packet().copy(settings = mapOf("../../secret" to "1"))))
        assertEquals(TransferError.BROKEN, broken(packet().copy(subscriptions = listOf(TransferChannelEntry("../x", null, null)))))
        assertEquals(TransferError.BROKEN, broken(packet().copy(favorites = listOf(TransferFavorite(1, "x", null, null, null, null, null, null)))))
        val link = packet().copy(subscriptions = listOf(TransferChannelEntry("UC1", null, "file:///data")))
        assertNull(TransferPacket.fromBytes(TransferSection.entries.associateWith(link::toBytes)).subscriptions.single().iconUrl)
    }

    @Test
    fun hugeFramesAreRefused() {
        val bytes = byteArrayOf(0x7F, 0, 0, 0, 1)
        assertEquals(TransferError.BROKEN, errorOf { TransferWire(ByteArrayInputStream(bytes), ByteArrayOutputStream()).read(1024) })
        assertEquals(TransferError.BROKEN, errorOf { TransferWire(ByteArrayInputStream(byteArrayOf(-1, 0, 0, 0, 1)), ByteArrayOutputStream()).read(1024) })
        assertEquals(5, DataInputStream(ByteArrayInputStream(bytes)).available())
    }

    @Test
    fun linkSurvivesTheWay() {
        val ticket = ticket()
        val addresses = listOf("192.168.178.20", "10.0.0.5", "fd00::1234").map(InetAddress::getByName)
        val link = TransferLink(TransferKind.TV, "Wohnzimmer mit einem sehr langen Namen äöü \uD83D\uDCFA", ticket.session, ticket.secret, 45_678, addresses)
        val text = link.toText()
        assertTrue(text.startsWith("https://toob.watch/t/#"))
        assertTrue(text.length <= 213)
        assertNotNull(watch.toob.common.utils.QrEncoder.encode(text))
        val read = TransferLink.parse(text)!!
        assertEquals(TransferKind.TV, read.kind)
        assertEquals(45_678, read.port)
        assertArrayEquals(ticket.session, read.session)
        assertArrayEquals(ticket.secret, read.secret)
        assertEquals(addresses, read.addresses)
        assertTrue(read.name.startsWith("Wohnzimmer"))
        listOf(null, "", "https://toob.watch/t/", "https://toob.watch/t/#", "https://toob.watch/t/#%%%", "https://toob.watch/t/#AAAA", text.dropLast(80)).forEach {
            assertNull(it, TransferLink.parse(it))
        }
    }

    @Test
    fun namesAreCleaned() {
        assertEquals("TV Bad", TransferDevice.cleanName("  TV\u202E\n Bad "))
        assertEquals(40, TransferDevice.cleanName("x".repeat(100)).length)
        assertNotEquals('\uD83D', TransferDevice.cleanName("x".repeat(39) + "\uD83D\uDCFA").last())
    }

    @Test
    fun onlyKnownSettingsAreRead() {
        val general = TransferSettings.groups.first { it.name == "general" }
        val stored = List(80) { if (it % 2 == 0) "geheim$it" else "true" }.joinToString(TransferSettings.DELIMITER)
        val read = TransferSettings.read(general, stored)
        assertTrue(read.isNotEmpty())
        assertTrue(read.all { it.value == "true" && it.key.substringAfter('#').toInt() in general.positions(true) })
        assertTrue(TransferSettings.read(general, null).isEmpty())
    }

    @Test
    fun onlyKnownSettingsAreReplaced() {
        val general = TransferSettings.groups.first { it.name == "general" }
        val own = List(80) { "false" }.joinToString(TransferSettings.DELIMITER)
        val received = (0 until 80).associate { "general#$it" to "true" } + mapOf("account#1" to "x", "general#200" to "true")
        val far = TransferSettings.split(TransferSettings.merge(general, own, received, isSameKind = false))!!
        val near = TransferSettings.split(TransferSettings.merge(general, own, received, isSameKind = true))!!
        fun changed(values: List<String>) = values.indices.filter { values[it] == "true" }.toSet()
        fun flags(isSameKind: Boolean) = general.positions(isSameKind).filterValues { it.type == 'b' || it.type == 't' }.keys
        assertEquals(80, far.size)
        assertEquals(flags(false), changed(far))
        assertEquals(flags(true), changed(near))
        assertTrue(changed(near).size > changed(far).size)
    }

    @Test
    fun badSettingValuesAreIgnored() {
        val general = TransferSettings.groups.first { it.name == "general" }
        val own = List(80) { "false" }.joinToString(TransferSettings.DELIMITER)
        val bad = listOf("1", "null", "true${TransferSettings.DELIMITER}true", "x".repeat(100))
        bad.forEach { assertNull(TransferSettings.merge(general, own, mapOf("general#7" to it), isSameKind = true)) }
        assertNull(TransferSettings.merge(general, own, mapOf("general#29" to "a${TransferSettings.DELIMITER}b"), isSameKind = true))
        assertNull(TransferSettings.merge(general, null, mapOf("general#7" to "true"), isSameKind = true))
        assertNull(TransferSettings.merge(general, "false", mapOf("general#7" to "true"), isSameKind = true))
    }

    @Test
    fun numbersOutsideTheirRangeAreIgnored() {
        fun merged(group: String, position: Int, value: String): String? {
            val own = List(80) { "own" }.joinToString(TransferSettings.DELIMITER)
            val result = TransferSettings.merge(TransferSettings.groups.first { it.name == group }, own, mapOf("$group#$position" to value), isSameKind = true)
            return TransferSettings.split(result)?.get(position)
        }
        assertEquals("6", merged("player", 13, "6"))
        listOf("-1", "7", "99999999999", "1.5", "").forEach { assertNull(it, merged("player", 13, it)) }
        assertEquals("-1", merged("player", 50, "-1"))
        assertEquals("150", merged("player", 50, "150"))
        assertNull(merged("player", 50, "0"))
        assertEquals("1.25", merged("player", 15, "1.25"))
        listOf("0", "-1", "NaN", "Infinity").forEach { assertNull(it, merged("player", 15, it)) }
        assertEquals("0.0", merged("player", 30, "0.0"))
        assertEquals("-1", merged("general", 8, "-1"))
        assertNull(merged("general", 8, "-2"))
        assertEquals("1%AR%274877906944", merged("ui", 17, "1%AR%274877906944"))
        assertNull(merged("ui", 17, "1%AR%99999999999999999999"))
        assertEquals("sponsor,1%AR%intro,-1", merged("sponsor", 6, "sponsor,1%AR%intro,-1"))
        assertNull(merged("sponsor", 6, "sponsor%AR%intro,1"))
        assertEquals("true", merged("media", 30, "true"))
    }

    private fun errorOf(block: () -> Unit): TransferError? = try {
        block()
        null
    } catch (e: TransferException) {
        e.error
    }
}
