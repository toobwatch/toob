package watch.toob.common.transfer

internal object TransferSettings {
    const val DELIMITER = "%OB%"
    const val LANGUAGE = "language"
    const val COUNTRY = "country"
    private const val MAX_VALUE = 200 * 1024
    private const val LONGEST_NUMBER = 24
    private const val ARRAY = "%AR%"
    private val ENTRY = Regex("(\\d+)([a-z])(?::(.+))?")
    private val ACTION = Regex("[a-z_]{1,60},-?[0-9]{1,4}")
    private val PLACE = Regex("[A-Za-z_]{0,12}")

    class Rule(val type: Char, private val ranges: List<ClosedFloatingPointRange<Double>>) {
        fun allows(value: String): Boolean = when (type) {
            'b' -> value == "true" || value == "false"
            'i' -> value.length <= LONGEST_NUMBER && value.toIntOrNull()?.let { isInside(it.toDouble()) } == true
            'l' -> value.length <= LONGEST_NUMBER && value.toLongOrNull()?.let { isInside(it.toDouble()) } == true
            'f' -> value.length <= LONGEST_NUMBER && value.toFloatOrNull()?.let { !it.isNaN() && !it.isInfinite() && isInside(it.toDouble()) } == true
            'n' -> isText(value) && items(value).all { it.toLongOrNull() != null }
            'a' -> isText(value) && items(value).all(ACTION::matches)
            else -> isText(value)
        }

        private fun isInside(value: Double) = ranges.isEmpty() || ranges.any { value in it }

        private fun isText(value: String) = value.length <= MAX_VALUE && !value.contains(DELIMITER) && value.none { it.isISOControl() && it != '\n' }

        private fun items(value: String) = if (value.isBlank() || value == "null") emptyList() else value.split(ARRAY)
    }

    class Group(val name: String, val key: String, everywhere: String, sameKind: String, val isRestricted: Boolean = false) {
        private val everywhere = parse(everywhere)
        private val sameKind = parse(sameKind)

        fun positions(isSameKind: Boolean): Map<Int, Rule> = if (isSameKind) everywhere + sameKind else everywhere

        private fun parse(text: String): Map<Int, Rule> = text.split(' ').filter { it.isNotEmpty() }.associate { entry ->
            val (position, type, limits) = ENTRY.matchEntire(entry)!!.destructured
            val ranges = limits.split('|').filter { it.isNotEmpty() }.map { range ->
                range.substringBefore("..").toDouble()..range.substringAfter("..").toDouble()
            }
            position.toInt() to Rule(type.first(), ranges)
        }
    }

    const val MEDIA = "media"

    val groups = listOf(
        Group(
            "general", "general_data",
            everywhere = "7b 15b 24b 25b 29t 35b 40b 47i:0..2 56b",
            sameKind = "3i:0..2 4b 5i:0..2 8i:-1..7 12b 16i:-1..7 18i:-1..7 26b 31b 36i:0..86400000 43b 44i:0..100 45i:-1..7 46b 48b 50b 51i:-1..7 54b 58i:0..2 60b 62b 64b 68i:0..2 72b 73b",
        ),
        Group(
            "ui", "main_ui_data2",
            everywhere = "4b 5i:0..4 6i:0..1 7i:0..20 8b 9b 10b 11f:0.1..100 12l:0..9e18 15i:0..3 16b 17n 18b 19b 20b 21i:0..2 22b 23l:0..9e18",
            sameKind = "1f:0.3..3 2f:0.3..3 3i:0..7 13i:0..2147483647 24i:0..1",
            isRestricted = true,
        ),
        Group(
            "player", "video_player_data",
            everywhere = "3i:0..3 6b 13i:0..6 15f:0.01..100 21b 28b 29b 34b 37i:100..600000 46b 51i:0..6 52t 53t 54t 55b 56b 57t 58f:0.01..10 59b 60t",
            sameKind = "0i:0..3 1i:0..600 4b 5b 7i:0..3 14i:0..4 30f:0|0.2..5 31b 33b 36b 39f:0.05..10 41b 42f:0..1 43b 50i:-1|10..1000",
            isRestricted = true,
        ),
        Group(
            "tweaks", "video_player_tweaks_data",
            everywhere = "16b 17b 20b 22b 25b 35b 36b 40b 44b 45b 46b 49b 50b 57b 58b 60b 62b 63b",
            sameKind = "11b 13i:0..2147483647 15b 19b 23b 24b 34b 39b 41b 52b 54b 55b 56b",
            isRestricted = true,
        ),
        Group("sponsor", "content_block_data", everywhere = "0b 6a 7t 8b 9t 10b 11l:0..600000", sameKind = ""),
        Group("search", "search_data", everywhere = "7b 8b 9b 11b", sameKind = "0b 1i:0..2147483647 2b 3b 10b", isRestricted = true),
        Group("titles", "DeArrowData", everywhere = "0b 1b 2b", sameKind = ""),
        Group(MEDIA, "media_service_data", everywhere = "18i:0..2147483647 19b 26b 29i:0..2147483647 30b", sameKind = ""),
    )

    fun split(data: String?): List<String>? = data?.takeIf { it.isNotEmpty() }?.split(DELIMITER)

    fun read(group: Group, data: String?): Map<String, String> {
        val values = split(data) ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        group.positions(true).forEach { (position, rule) ->
            val value = values.getOrNull(position)
            if (value != null && rule.allows(value)) result["${group.name}#$position"] = value
        }
        return result
    }

    fun merge(group: Group, own: String?, received: Map<String, String>, isSameKind: Boolean): String? {
        val values = split(own)?.toMutableList() ?: return null
        var isChanged = false
        group.positions(isSameKind).forEach { (position, rule) ->
            val value = received["${group.name}#$position"] ?: return@forEach
            if (position in values.indices && values[position] != value && rule.allows(value)) {
                values[position] = value
                isChanged = true
            }
        }
        return if (isChanged) values.joinToString(DELIMITER) else null
    }

    fun isPlace(value: String): Boolean = PLACE.matches(value)
}
