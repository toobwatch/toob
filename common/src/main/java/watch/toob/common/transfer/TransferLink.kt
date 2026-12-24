package watch.toob.common.transfer

import java.io.ByteArrayOutputStream
import java.net.InetAddress

class TransferLink(
    val kind: TransferKind,
    val name: String,
    val session: ByteArray,
    val secret: ByteArray,
    val port: Int,
    val addresses: List<InetAddress>,
) {
    fun toText(): String {
        val bytes = ByteArrayOutputStream()
        bytes.write(VERSION)
        bytes.write(kind.id)
        bytes.write(port ushr 8)
        bytes.write(port and 0xFF)
        bytes.write(session)
        bytes.write(secret)
        val used = addresses.take(MAX_ADDRESSES)
        bytes.write(used.size)
        used.forEach { address ->
            bytes.write(address.address.size)
            bytes.write(address.address)
        }
        bytes.write(shortName(name))
        return PREFIX + encode(bytes.toByteArray())
    }

    companion object {
        const val HOST = "toob.watch"
        const val PATH = "/t/"
        private const val PREFIX = "https://$HOST$PATH#"
        private const val VERSION = 1
        private const val MAX_ADDRESSES = 3
        private const val MAX_NAME = 32
        private const val MAX_TEXT = 400
        private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

        fun parse(text: String?): TransferLink? {
            val data = text?.substringAfter('#', "")?.takeIf { it.length in 1..MAX_TEXT } ?: return null
            val bytes = decode(data) ?: return null
            return runCatching { read(bytes) }.getOrNull()
        }

        private fun read(bytes: ByteArray): TransferLink? {
            var at = 0
            fun byte(): Int = bytes[at++].toInt() and 0xFF
            fun part(size: Int): ByteArray = bytes.copyOfRange(at, at + size).also {
                if (at + size > bytes.size) throw IndexOutOfBoundsException()
                at += size
            }

            if (byte() != VERSION) return null
            val kind = TransferKind.of(byte())
            val port = byte() shl 8 or byte()
            val session = part(TransferTicket.SESSION_SIZE)
            val secret = part(TransferTicket.SECRET_SIZE)
            val count = byte()
            if (port == 0 || count > MAX_ADDRESSES) return null
            val addresses = List(count) {
                val size = byte()
                if (size != 4 && size != 16) return null
                InetAddress.getByAddress(part(size))
            }
            val name = TransferDevice.cleanName(String(part(bytes.size - at), Charsets.UTF_8))
            return TransferLink(kind, name, session, secret, port, addresses)
        }

        private fun shortName(name: String): ByteArray {
            var text = TransferDevice.cleanName(name)
            while (text.toByteArray().size > MAX_NAME) {
                text = text.dropLast(if (text.length > 1 && text.last().isLowSurrogate()) 2 else 1)
            }
            return text.toByteArray()
        }

        private fun encode(bytes: ByteArray): String = buildString {
            var at = 0
            while (at < bytes.size) {
                val left = bytes.size - at
                val group = (0 until 3).fold(0) { all, index -> all shl 8 or if (index < left) bytes[at + index].toInt() and 0xFF else 0 }
                for (index in 0..minOf(left, 3)) append(ALPHABET[group ushr (18 - index * 6) and 0x3F])
                at += 3
            }
        }

        private fun decode(text: String): ByteArray? {
            if (text.length % 4 == 1) return null
            val out = ByteArrayOutputStream()
            var at = 0
            while (at < text.length) {
                val part = text.substring(at, minOf(at + 4, text.length))
                var group = 0
                for (index in 0 until 4) {
                    val value = if (index < part.length) ALPHABET.indexOf(part[index]) else 0
                    if (value < 0) return null
                    group = group shl 6 or value
                }
                for (index in 0 until part.length - 1) out.write(group ushr (16 - index * 8) and 0xFF)
                at += 4
            }
            return out.toByteArray()
        }
    }
}
