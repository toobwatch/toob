package watch.toob.common.transfer

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object TransferSrp {
    const val SIZE = 256
    const val SALT_SIZE = 16
    const val PROOF_SIZE = 32
    private const val HASH = "SHA-256"
    private const val HMAC = "HmacSHA256"
    private const val EXPONENT_BITS = 256

    val prime = BigInteger(
        "AC6BDB41324A9A9BF166DE5E1389582FAF72B6651987EE07FC3192943DB56050" +
            "A37329CBB4A099ED8193E0757767A13DD52312AB4B03310DCD7F48A9DA04FD50" +
            "E8083969EDB767B0CF6095179A163AB3661A05FBD5FAAAE82918A9962F0B93B8" +
            "55F97993EC975EEAA80D740ADBF4FF747359D041D5C33EA71D281E446B14773B" +
            "CA97B43A23FB801676BD207A436C6481F1D2B9078717461A5B9D32E688F87748" +
            "544523B524B0D57D5EA77A2775D2ECFA032CFBDBF52FB3786160279004E57AE6" +
            "AF874E7303CE53299CCC041C7BC308D82A5698F3A8D0C38271AE35F8E9DBFBB6" +
            "94B5C803D89F7AE435DE236D525F54759B65E372FCD68EF20FA7111F9E4AFF73",
        16,
    )
    private val generator = BigInteger.valueOf(2)
    private val multiplier = number(hash(pad(prime), pad(generator)))

    class Keys(val senderKey: ByteArray, val receiverKey: ByteArray, val senderProof: ByteArray, val receiverProof: ByteArray)

    class Sender(random: SecureRandom, private val mode: Int, private val session: ByteArray, private val secret: ByteArray) {
        private val private = exponent(random)
        val public: ByteArray = pad(generator.modPow(private, prime))

        fun agree(salt: ByteArray, receiverPublic: ByteArray): Keys {
            val other = publicNumber(receiverPublic)
            val mix = mixer(public, receiverPublic)
            val x = passwordNumber(mode, session, salt, secret)
            val base = other.subtract(multiplier.multiply(generator.modPow(x, prime))).mod(prime)
            if (base.signum() == 0) throw TransferException(TransferError.BROKEN)
            val shared = base.modPow(private.add(mix.multiply(x)), prime)
            return derive(shared, mode, session, salt, public, receiverPublic)
        }
    }

    class Receiver(random: SecureRandom, private val mode: Int, private val session: ByteArray, secret: ByteArray) {
        private val private = exponent(random)
        val salt = ByteArray(SALT_SIZE).also(random::nextBytes)
        private val verifier = generator.modPow(passwordNumber(mode, session, salt, secret), prime)
        val public: ByteArray = pad(multiplier.multiply(verifier).add(generator.modPow(private, prime)).mod(prime))

        fun agree(senderPublic: ByteArray): Keys {
            val other = publicNumber(senderPublic)
            val mix = mixer(senderPublic, public)
            val shared = other.multiply(verifier.modPow(mix, prime)).mod(prime).modPow(private, prime)
            return derive(shared, mode, session, salt, senderPublic, public)
        }
    }

    fun isSame(first: ByteArray, second: ByteArray): Boolean = MessageDigest.isEqual(first, second)

    private fun derive(shared: BigInteger, mode: Int, session: ByteArray, salt: ByteArray, senderPublic: ByteArray, receiverPublic: ByteArray): Keys {
        val transcript = hash("toob-transfer-1".toByteArray(), byteArrayOf(mode.toByte()), session, salt, senderPublic, receiverPublic)
        val main = hmac(transcript, pad(shared))
        val senderProof = hmac(expand(main, "sender proof"), transcript)
        return Keys(
            senderKey = expand(main, "sender data"),
            receiverKey = expand(main, "receiver data"),
            senderProof = senderProof,
            receiverProof = hmac(expand(main, "receiver proof"), transcript + senderProof),
        )
    }

    private fun publicNumber(bytes: ByteArray): BigInteger {
        if (bytes.size != SIZE) throw TransferException(TransferError.BROKEN)
        val value = number(bytes)
        if (value >= prime || value.mod(prime).signum() == 0) throw TransferException(TransferError.BROKEN)
        return value
    }

    private fun mixer(senderPublic: ByteArray, receiverPublic: ByteArray): BigInteger {
        val mix = number(hash(senderPublic, receiverPublic))
        if (mix.signum() == 0) throw TransferException(TransferError.BROKEN)
        return mix
    }

    private fun passwordNumber(mode: Int, session: ByteArray, salt: ByteArray, secret: ByteArray): BigInteger =
        number(hash(salt, hash("toob:$mode:".toByteArray(), session, byteArrayOf(':'.code.toByte()), secret)))

    private fun exponent(random: SecureRandom): BigInteger {
        while (true) {
            val value = BigInteger(EXPONENT_BITS, random)
            if (value.bitLength() > EXPONENT_BITS / 2) return value
        }
    }

    private fun expand(main: ByteArray, label: String): ByteArray = hmac(main, label.toByteArray() + 1)

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance(HMAC).run {
        init(SecretKeySpec(key, HMAC))
        doFinal(data)
    }

    private fun hash(vararg parts: ByteArray): ByteArray = MessageDigest.getInstance(HASH).run {
        parts.forEach(::update)
        digest()
    }

    private fun number(bytes: ByteArray) = BigInteger(1, bytes)

    private fun pad(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        val start = if (raw.size > SIZE) raw.size - SIZE else 0
        return ByteArray(SIZE).also { raw.copyInto(it, SIZE - (raw.size - start), start) }
    }
}
