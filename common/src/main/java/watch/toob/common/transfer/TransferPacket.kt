package watch.toob.common.transfer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

enum class TransferKind(val id: Int) {
    TV(1),
    PHONE(2);

    companion object {
        fun of(id: Int): TransferKind = if (id == TV.id) TV else PHONE
    }
}

enum class TransferSection(val id: Int) {
    SETTINGS(1),
    SUBSCRIPTIONS(2),
    FAVORITES(3),
    HISTORY(4);

    companion object {
        fun of(id: Int): TransferSection = entries.firstOrNull { it.id == id } ?: throw TransferException(TransferError.BROKEN)
    }
}

data class TransferDevice(val kind: TransferKind, val name: String) {
    fun toBytes(): ByteArray = write {
        writeByte(kind.id)
        writeText(cleanName(name))
    }

    companion object {
        private const val MAX_NAME = 40

        fun fromBytes(bytes: ByteArray): TransferDevice = read(bytes) {
            TransferDevice(TransferKind.of(readUnsignedByte()), cleanName(readText().orEmpty()))
        }

        fun cleanName(name: String): String {
            val plain = name.filter { char -> !char.isISOControl() && Character.getType(char) != Character.FORMAT.toInt() }.trim()
            if (plain.length <= MAX_NAME) return plain
            val end = if (plain[MAX_NAME - 1].isHighSurrogate()) MAX_NAME - 1 else MAX_NAME
            return plain.substring(0, end).trim()
        }
    }
}

data class TransferChannelEntry(val id: String, val title: String?, val iconUrl: String?)

data class TransferFavorite(
    val type: Int,
    val title: String?,
    val subtitle: String?,
    val playlistId: String?,
    val playlistParams: String?,
    val channelId: String?,
    val imageUrl: String?,
    val badge: String?,
)

data class TransferVideo(
    val videoId: String,
    val title: String?,
    val author: String?,
    val channelId: String?,
    val info: String?,
    val imageUrl: String?,
    val positionMs: Long,
    val durationMs: Long,
    val viewedAt: Long,
    val isLive: Boolean,
    val isShorts: Boolean,
    val isDismissed: Boolean,
)

data class TransferPacket(
    val settings: Map<String, String>,
    val subscriptions: List<TransferChannelEntry>,
    val favorites: List<TransferFavorite>,
    val history: List<TransferVideo>,
) {
    val counts: TransferCounts get() = TransferCounts(subscriptions.size, favorites.size, history.size)

    fun toBytes(section: TransferSection): ByteArray = write {
        when (section) {
            TransferSection.SETTINGS -> writeItems(settings.entries.toList()) {
                writeText(it.key)
                writeText(it.value)
            }
            TransferSection.SUBSCRIPTIONS -> writeItems(subscriptions) {
                writeText(it.id)
                writeText(it.title)
                writeText(it.iconUrl)
            }
            TransferSection.FAVORITES -> writeItems(favorites) {
                writeInt(it.type)
                writeText(it.title)
                writeText(it.subtitle)
                writeText(it.playlistId)
                writeText(it.playlistParams)
                writeText(it.channelId)
                writeText(it.imageUrl)
                writeText(it.badge)
            }
            TransferSection.HISTORY -> writeItems(history) {
                writeText(it.videoId)
                writeText(it.title)
                writeText(it.author)
                writeText(it.channelId)
                writeText(it.info)
                writeText(it.imageUrl)
                writeLong(it.positionMs)
                writeLong(it.durationMs)
                writeLong(it.viewedAt)
                writeBoolean(it.isLive)
                writeBoolean(it.isShorts)
                writeBoolean(it.isDismissed)
            }
        }
    }

    companion object {
        const val MAX_SECTION = 4 * 1024 * 1024
        private const val MAX_SETTINGS = 400
        private const val MAX_CHANNELS = 5_000
        private const val MAX_FAVORITES = 1_000
        private const val MAX_VIDEOS = 1_000
        private const val MAX_ID = 128
        private val ID = Regex("[A-Za-z0-9_@.\\-]{1,$MAX_ID}")
        private val SETTING = Regex("[a-z_]{1,40}(#[0-9]{1,3})?")

        fun fromBytes(sections: Map<TransferSection, ByteArray>): TransferPacket {
            fun <T> parse(section: TransferSection, block: DataInputStream.() -> T): T =
                read(sections[section] ?: throw TransferException(TransferError.BROKEN), block)

            return TransferPacket(
                settings = parse(TransferSection.SETTINGS) {
                    readItems(MAX_SETTINGS) {
                        val key = readText()
                        val value = readText()
                        if (key == null || value == null || !SETTING.matches(key)) throw TransferException(TransferError.BROKEN)
                        key to value
                    }.toMap()
                },
                subscriptions = parse(TransferSection.SUBSCRIPTIONS) {
                    readItems(MAX_CHANNELS) { TransferChannelEntry(readId(), readText(), readLink()) }
                },
                favorites = parse(TransferSection.FAVORITES) {
                    readItems(MAX_FAVORITES) {
                        TransferFavorite(readInt(), readText(), readText(), readOptionalId(), readText(), readOptionalId(), readLink(), readText())
                    }.onEach { if (it.playlistId == null && it.channelId == null) throw TransferException(TransferError.BROKEN) }
                },
                history = parse(TransferSection.HISTORY) {
                    readItems(MAX_VIDEOS) {
                        TransferVideo(
                            videoId = readId(),
                            title = readText(),
                            author = readText(),
                            channelId = readOptionalId(),
                            info = readText(),
                            imageUrl = readLink(),
                            positionMs = readLong().coerceAtLeast(0),
                            durationMs = readLong().coerceAtLeast(0),
                            viewedAt = readLong().coerceAtLeast(0),
                            isLive = readBoolean(),
                            isShorts = readBoolean(),
                            isDismissed = readBoolean(),
                        )
                    }
                },
            )
        }

        fun isId(text: String?): Boolean = text != null && ID.matches(text)

        private fun DataInputStream.readId(): String = readText()?.takeIf(ID::matches) ?: throw TransferException(TransferError.BROKEN)

        private fun DataInputStream.readOptionalId(): String? = readText()?.also { if (!ID.matches(it)) throw TransferException(TransferError.BROKEN) }

        private fun DataInputStream.readLink(): String? = readText()?.takeIf { it.startsWith("https://") }
    }
}

data class TransferCounts(val subscriptions: Int, val favorites: Int, val history: Int) {
    fun toBytes(): ByteArray = write {
        writeInt(subscriptions)
        writeInt(favorites)
        writeInt(history)
    }

    companion object {
        fun fromBytes(bytes: ByteArray): TransferCounts = read(bytes) { TransferCounts(readInt(), readInt(), readInt()) }
    }
}

private const val MAX_TEXT = 512 * 1024
private const val NO_TEXT = -1

private class LimitedBytes : OutputStream() {
    val bytes = ByteArrayOutputStream()

    override fun write(value: Int) {
        check(1)
        bytes.write(value)
    }

    override fun write(data: ByteArray, offset: Int, length: Int) {
        check(length)
        bytes.write(data, offset, length)
    }

    private fun check(added: Int) {
        if (bytes.size() + added > TransferPacket.MAX_SECTION) throw TransferException(TransferError.TOO_LARGE)
    }
}

private fun write(block: DataOutputStream.() -> Unit): ByteArray {
    val target = LimitedBytes()
    DataOutputStream(target).apply(block).flush()
    return target.bytes.toByteArray()
}

private fun <T> read(bytes: ByteArray, block: DataInputStream.() -> T): T = try {
    DataInputStream(ByteArrayInputStream(bytes)).run {
        block().also { if (read() != -1) throw TransferException(TransferError.BROKEN) }
    }
} catch (e: TransferException) {
    throw e
} catch (e: IOException) {
    throw TransferException(TransferError.BROKEN, e)
}

private fun <T> DataOutputStream.writeItems(items: List<T>, block: DataOutputStream.(T) -> Unit) {
    writeInt(items.size)
    items.forEach { block(it) }
}

private fun <T> DataInputStream.readItems(max: Int, block: DataInputStream.() -> T): List<T> {
    val count = readInt()
    if (count < 0 || count > max) throw TransferException(TransferError.BROKEN)
    return ArrayList<T>().also { list -> repeat(count) { list.add(block()) } }
}

private fun DataOutputStream.writeText(text: String?) {
    val bytes = text?.toByteArray()
    writeInt(bytes?.size ?: NO_TEXT)
    if (bytes != null) write(bytes)
}

private fun DataInputStream.readText(): String? {
    val size = readInt()
    if (size == NO_TEXT) return null
    if (size < 0 || size > MAX_TEXT || size > available()) throw TransferException(TransferError.BROKEN)
    val bytes = ByteArray(size).also(::readFully)
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (e: CharacterCodingException) {
        throw TransferException(TransferError.BROKEN, e)
    }
}
