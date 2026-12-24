package watch.toob.tv.redesign.data

private val BareCount = Regex("""[\d.,'’٫٬\s\u00A0\u202F]*\d[\s\u00A0\u202F]*(k|m|b|n|t|e|tr|mn|mill|milj|tuh|tys|tsd|mio|mrd|mln|mld|md|mil|mii|mi|bi|jt|rb|tn|tis|тыс|тис|млн|млрд|χιλ|εκ|ألف|مليون|लाख|万|億|亿|萬|천|만|억)?\.?""", RegexOption.IGNORE_CASE)
private val DirectionMarks = Regex("""[\u200E\u200F\u061C\u202A-\u202E\u2066-\u2069]""")
private val DateLike = Regex("""\d{1,2}[./-]\s*\d{1,2}[./-]\s*\d{2,4}\.?|\d{4}[./-]\s*\d{1,2}[./-]\s*\d{1,2}\.?""")
private val DoubledWord = Regex("""(\s\p{L}{3,})\1$""")
private val YearLike = Regex("""(19|20)\d\d""")

internal fun withViewsWord(parts: List<String>, word: (String) -> String): List<String> {
    val index = parts.indexOfFirst { part -> part.replace(DirectionMarks, "").let { BareCount.matches(it) && !DateLike.matches(it.trim()) } }
    if (index < 0) return parts
    val dated = parts.getOrNull(index + 1)?.any(Char::isDigit) == true
    if (!dated && YearLike.matches(parts[index].replace(DirectionMarks, ""))) return parts
    return parts.mapIndexed { i, part -> if (i == index) word(part) else part }
}

internal fun withoutMarks(part: String): String = part.replace(DirectionMarks, "")

internal fun withoutDoubledWord(part: String): String = part.replace(DoubledWord, "$1")
