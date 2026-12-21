package watch.toob.tv.redesign.ui

import java.util.Locale

internal object SearchKeyboard {
    private const val PAGE = 36
    private const val SYMBOLS = "# & @ . , - ' ! ? + : / \" ( ) _ % * = $ €"

    private val latin = split("A B C D E F G H I J K L M N O P Q R S T U V W X Y Z 0 1 2 3 4 5 6 7 8 9")

    private val scripts = mapOf(
        "ru" to "А Б В Г Д Е Ё Ж З И Й К Л М Н О П Р С Т У Ф Х Ц Ч Ш Щ Ъ Ы Ь Э Ю Я",
        "uk" to "А Б В Г Ґ Д Е Є Ж З И І Ї Й К Л М Н О П Р С Т У Ф Х Ц Ч Ш Щ Ь Ю Я '",
        "be" to "А Б В Г Д Е Ё Ж З І Й К Л М Н О П Р С Т У Ў Ф Х Ц Ч Ш Ы Ь Э Ю Я '",
        "bg" to "А Б В Г Д Е Ж З И Й К Л М Н О П Р С Т У Ф Х Ц Ч Ш Щ Ъ Ь Ю Я",
        "sr" to "А Б В Г Д Ђ Е Ж З И Ј К Л Љ М Н Њ О П Р С Т Ћ У Ф Х Ц Ч Џ Ш",
        "el" to "Α Β Γ Δ Ε Ζ Η Θ Ι Κ Λ Μ Ν Ξ Ο Π Ρ Σ ς Τ Υ Φ Χ Ψ Ω Ά Έ Ή Ί Ό Ύ Ώ",
        "hy" to "Ա Բ Գ Դ Ե Զ Է Ը Թ Ժ Ի Լ Խ Ծ Կ Հ Ձ Ղ Ճ Մ Յ Ն Շ Ո Չ Պ Ջ Ռ Ս Վ Տ Ր Ց Ւ Փ Ք Օ Ֆ և",
        "ka" to "ა ბ გ დ ე ვ ზ თ ი კ ლ მ ნ ო პ ჟ რ ს ტ უ ფ ქ ღ ყ შ ჩ ც ძ წ ჭ ხ ჯ ჰ",
        "ar" to "ا ب ت ث ج ح خ د ذ ر ز س ش ص ض ط ظ ع غ ف ق ك ل م ن ه و ي ة ى أ إ آ ء ؤ ئ",
        "fa" to "ا آ ب پ ت ث ج چ ح خ د ذ ر ز ژ س ش ص ض ط ظ ع غ ف ق ک گ ل م ن و ه ی ئ ء أ",
        "he" to "א ב ג ד ה ו ז ח ט י כ ך ל מ ם נ ן ס ע פ ף צ ץ ק ר ש ת",
        "hi" to "अ आ इ ई उ ऊ ए ऐ ओ औ ऋ क ख ग घ च छ ज झ ट ठ ड ढ ण त थ द ध न प फ ब भ म य र " +
            "ल व श ष स ह ा ि ी ु ू े ै ो ौ ं ँ ः ् ृ ़ ङ ञ ॉ क्ष त्र ज्ञ",
        "bn" to "অ আ ই ঈ উ ঊ ঋ এ ঐ ও ঔ ক খ গ ঘ ঙ চ ছ জ ঝ ঞ ট ঠ ড ঢ ণ ত থ দ ধ ন প ফ ব ভ ম " +
            "য র ল শ ষ স হ ড় ঢ় য় ৎ া ি ী ু ূ ৃ ে ৈ ো ৌ ং ঃ ঁ ্",
        "te" to "అ ఆ ఇ ఈ ఉ ఊ ఋ ఎ ఏ ఐ ఒ ఓ ఔ క ఖ గ ఘ చ ఛ జ ఝ ట ఠ డ ఢ ణ త థ ద ధ న ప ఫ బ భ మ " +
            "య ర ల వ శ ష స హ ళ ఱ ా ి ీ ు ూ ృ ె ే ై ొ ో ౌ ం ః ్ ఙ ఞ",
        "th" to "ก ข ค ฆ ง จ ฉ ช ซ ฌ ญ ฎ ฏ ฐ ฑ ฒ ณ ด ต ถ ท ธ น บ ป ผ ฝ พ ฟ ภ ม ย ร ล ว ศ " +
            "ษ ส ห ฬ อ ฮ ะ า ำ เ แ โ ใ ไ ๆ ฯ ั ิ ี ึ ื ุ ู ็ ่ ้ ๊ ๋ ์",
        "ja" to "あ い う え お か き く け こ さ し す せ そ た ち つ て と な に ぬ ね の は ひ ふ へ ほ ま み む め も や " +
            "ゆ よ ら り る れ ろ わ を ん ー っ ゃ ゅ ょ が ぎ ぐ げ ご ざ じ ず ぜ ぞ だ づ で ど ば び ぶ べ ぼ ぱ ぴ " +
            "ぷ ぺ ぽ ぁ ぃ ぅ ぇ ぉ ぢ ゔ",
        "ko" to "ㄱ ㄴ ㄷ ㄹ ㅁ ㅂ ㅅ ㅇ ㅈ ㅊ ㅋ ㅌ ㅍ ㅎ ㄲ ㄸ ㅃ ㅆ ㅉ ㅏ ㅑ ㅓ ㅕ ㅗ ㅛ ㅜ ㅠ ㅡ ㅣ ㅐ ㅒ ㅔ ㅖ",
    )

    private val accents = mapOf(
        "de" to "Ä Ö Ü ß",
        "fr" to "É È Ê Ë À Â Ç Î Ï Ô Ù Û Ü Œ Æ",
        "es" to "Á É Í Ó Ú Ñ Ü ¿ ¡",
        "gl" to "Á É Í Ó Ú Ñ Ü ¿ ¡",
        "ca" to "À É È Í Ï Ó Ò Ú Ü Ç ·",
        "it" to "À È É Ì Ò Ù",
        "pt" to "Á À Â Ã É Ê Í Ó Ô Õ Ú Ç",
        "ro" to "Ă Â Î Ș Ț",
        "nl" to "É Ë Ï Ó Ö Ü",
        "da" to "Æ Ø Å",
        "nb" to "Æ Ø Å",
        "sv" to "Å Ä Ö",
        "fi" to "Ä Ö Å",
        "et" to "Ä Ö Ü Õ Š Ž",
        "pl" to "Ą Ć Ę Ł Ń Ó Ś Ź Ż",
        "cs" to "Á Č Ď É Ě Í Ň Ó Ř Š Ť Ú Ů Ý Ž",
        "sk" to "Á Ä Č Ď É Í Ĺ Ľ Ň Ó Ô Ŕ Š Ť Ú Ý",
        "hr" to "Č Ć Đ Š Ž",
        "sl" to "Č Š Ž",
        "hu" to "Á É Í Ó Ö Ő Ú Ü Ű",
        "tr" to "Ç Ğ ı Ö Ş Ü",
        "az" to "Ə Ç Ğ ı Ö Ş Ü",
        "lt" to "Ą Č Ę Ė Į Š Ų Ū Ž",
        "lv" to "Ā Č Ē Ģ Ī Ķ Ļ Ņ Š Ū Ž",
        "sq" to "Ç Ë",
        "vi" to "Ă Â Đ Ê Ô Ơ Ư Á À Ả Ã Ạ É È Ẻ Ẽ Ẹ Í Ì Ỉ Ĩ Ị Ó Ò Ỏ Õ Ọ Ú Ù Ủ Ũ Ụ Ý Ỳ Ỷ Ỹ " +
            "Ỵ Ắ Ằ Ẳ Ẵ Ặ Ấ Ầ Ẩ Ẫ Ậ Ế Ề Ể Ễ Ệ Ố Ồ Ổ Ỗ Ộ Ớ Ờ Ở Ỡ Ợ Ứ Ừ Ử Ữ Ự",
    )

    fun pages(language: String): List<List<String>> {
        val code = when (language) {
            "iw" -> "he"
            "mo" -> "ro"
            "no", "nn" -> "nb"
            else -> language
        }
        val own = scripts[code]
        if (own != null) return split(own).chunked(PAGE) + listOf(latin)
        val extra = accents[code]?.let { "$it $SYMBOLS" } ?: SYMBOLS
        return listOf(latin) + split(extra).chunked(PAGE)
    }

    fun label(key: String): String =
        if (Character.getType(key.first()) in MARKS) "\u25CC$key" else key

    fun append(text: String, key: String): String {
        val typed = key.lowercase(Locale.ROOT)
        return if (typed.length == 1 && typed[0] in '\u3131'..'\u3163') Hangul.append(text, typed[0]) else text + typed
    }

    private val MARKS = setOf(
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt(),
    )

    private fun split(keys: String) = keys.split(' ')
}

internal object Hangul {
    private const val LEADS = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"
    private const val VOWELS = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ"
    private const val TAILS = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ"
    private const val FIRST = '\uAC00'
    private const val LAST = '\uD7A3'

    private val doubleVowels = mapOf(
        "ㅗㅏ" to 'ㅘ', "ㅗㅐ" to 'ㅙ', "ㅗㅣ" to 'ㅚ', "ㅜㅓ" to 'ㅝ', "ㅜㅔ" to 'ㅞ', "ㅜㅣ" to 'ㅟ', "ㅡㅣ" to 'ㅢ',
    )
    private val doubleTails = mapOf(
        "ㄱㅅ" to 'ㄳ', "ㄴㅈ" to 'ㄵ', "ㄴㅎ" to 'ㄶ', "ㄹㄱ" to 'ㄺ', "ㄹㅁ" to 'ㄻ', "ㄹㅂ" to 'ㄼ',
        "ㄹㅅ" to 'ㄽ', "ㄹㅌ" to 'ㄾ', "ㄹㅍ" to 'ㄿ', "ㄹㅎ" to 'ㅀ', "ㅂㅅ" to 'ㅄ',
    )

    fun append(text: String, jamo: Char): String {
        val last = text.lastOrNull() ?: return jamo.toString()
        val rest = text.dropLast(1)
        val vowel = jamo in VOWELS
        if (last in LEADS) return if (vowel) rest + syllable(last, jamo, ' ') else text + jamo
        if (last !in FIRST..LAST) return text + jamo
        val index = last - FIRST
        val lead = LEADS[index / 588]
        val middle = VOWELS[index % 588 / 28]
        val tail = TAILS[index % 28]
        if (vowel) {
            if (tail == ' ') {
                val joined = doubleVowels["$middle$jamo"] ?: return text + jamo
                return rest + syllable(lead, joined, ' ')
            }
            val pair = doubleTails.entries.firstOrNull { it.value == tail }?.key
            val kept = pair?.get(0) ?: ' '
            val moved = pair?.get(1) ?: tail
            return rest + syllable(lead, middle, kept) + syllable(moved, jamo, ' ')
        }
        if (tail == ' ') return if (jamo in TAILS) rest + syllable(lead, middle, jamo) else text + jamo
        val joined = doubleTails["$tail$jamo"] ?: return text + jamo
        return rest + syllable(lead, middle, joined)
    }

    private fun syllable(lead: Char, vowel: Char, tail: Char): Char =
        FIRST + (LEADS.indexOf(lead) * 588 + VOWELS.indexOf(vowel) * 28 + TAILS.indexOf(tail))
}
