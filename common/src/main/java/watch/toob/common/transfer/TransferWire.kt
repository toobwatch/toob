package watch.toob.common.transfer

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class TransferError(val id: Int) {
    BROKEN(1),
    WRONG_CODE(2),
    EXPIRED(3),
    BUSY(4),
    OTHER_SESSION(5),
    VERSION(6),
    CANCELLED(7),
    LOST(8),
    NOT_FOUND(9),
    TOO_MANY(10),
    TOO_LARGE(11),
    NOT_SAVED(12),
    NO_WIFI(13);

    companion object {
        fun of(id: Int): TransferError = entries.firstOrNull { it.id == id } ?: BROKEN
    }
}

class TransferException(val error: TransferError, cause: Throwable? = null) : IOException(error.name, cause)

internal class TransferFrame(val type: Int, val data: ByteArray)

internal class TransferWire(input: InputStream, output: OutputStream) {
    private val input = DataInputStream(input)
    private val output = DataOutputStream(output)

    fun write(type: Int, data: ByteArray) {
        output.write(ByteArray(HEAD + data.size).also { frame ->
            val size = data.size
            for (at in 0 until 4) frame[at] = (size ushr (24 - at * 8)).toByte()
            frame[4] = type.toByte()
            data.copyInto(frame, HEAD)
        })
        output.flush()
    }

    fun read(maxSize: Int): TransferFrame {
        val size = input.readInt()
        if (size < 0 || size > maxSize) throw TransferException(TransferError.BROKEN)
        val type = input.readUnsignedByte()
        return TransferFrame(type, ByteArray(size).also(input::readFully))
    }

    private companion object {
        const val HEAD = 5
    }
}

internal class TransferChannel(private val wire: TransferWire, sendKey: ByteArray, receiveKey: ByteArray) {
    private val sendKey = SecretKeySpec(sendKey, "AES")
    private val receiveKey = SecretKeySpec(receiveKey, "AES")
    private var sent = 0L
    private var received = 0L
    private val sending = Any()

    fun send(type: Int, data: ByteArray = ByteArray(0)) {
        synchronized(sending) {
            val plain = ByteArray(data.size + 1)
            plain[0] = type.toByte()
            data.copyInto(plain, 1)
            wire.write(RECORD, crypt(Cipher.ENCRYPT_MODE, sendKey, sent++, plain))
        }
    }

    fun receive(): TransferFrame {
        val frame = wire.read(MAX_DATA + 1 + TAG_BITS / 8)
        if (frame.type != RECORD) throw TransferException(TransferError.BROKEN)
        val plain = crypt(Cipher.DECRYPT_MODE, receiveKey, received++, frame.data)
        if (plain.isEmpty()) throw TransferException(TransferError.BROKEN)
        return TransferFrame(plain[0].toInt() and 0xFF, plain.copyOfRange(1, plain.size))
    }

    private fun crypt(mode: Int, key: SecretKeySpec, counter: Long, data: ByteArray): ByteArray = try {
        val nonce = ByteArray(NONCE_SIZE)
        for (at in 0 until 8) nonce[NONCE_SIZE - 1 - at] = (counter ushr (at * 8)).toByte()
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, key, GCMParameterSpec(TAG_BITS, nonce))
            doFinal(data)
        }
    } catch (e: GeneralSecurityException) {
        throw TransferException(TransferError.BROKEN, e)
    }

    companion object {
        const val RECORD = 20
        const val MAX_DATA = 32 * 1024
        private const val NONCE_SIZE = 12
        private const val TAG_BITS = 128
    }
}
