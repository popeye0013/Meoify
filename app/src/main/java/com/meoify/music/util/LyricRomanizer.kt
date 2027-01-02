package com.meoify.music.util

/**
 * Lightweight offline transliterator for non-Latin lyrics (Devanagari/Hindi,
 * Tamil, Malayalam, Arabic, Hangul/Korean, Hiragana/Katakana, Cyrillic, and Greek) so
 * users can read lyrics in Latin script with zero network calls or heavy ML dependencies.
 */
object LyricRomanizer {
    private val cyrillic = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo",
        'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m",
        'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u",
        'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "shch",
        'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya",
    )

    private val greek = mapOf(
        'α' to "a", 'β' to "v", 'γ' to "g", 'δ' to "d", 'ε' to "e", 'ζ' to "z", 'η' to "i",
        'θ' to "th", 'ι' to "i", 'κ' to "k", 'λ' to "l", 'μ' to "m", 'ν' to "n", 'ξ' to "x",
        'ο' to "o", 'π' to "p", 'ρ' to "r", 'σ' to "s", 'ς' to "s", 'τ' to "t", 'υ' to "y",
        'φ' to "f", 'χ' to "ch", 'ψ' to "ps", 'ω' to "o", 'ά' to "a", 'έ' to "e", 'ή' to "i",
        'ί' to "i", 'ό' to "o", 'ύ' to "y", 'ώ' to "o",
    )

    private val devanagariConsonants = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        '\u0958' to "q", '\u0959' to "kh", '\u095A' to "gh", '\u095B' to "z",
        '\u095C' to "r", '\u095D' to "rh", '\u095E' to "f",
    )

    private val devanagariVowels = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au",
        'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
        'ं' to "n", 'ँ' to "n", 'ः' to "h", '्' to "",
    )

    private val tamilConsonants = mapOf(
        '\u0B95' to "k", '\u0B99' to "ng", '\u0B9A' to "ch", '\u0B9C' to "j", '\u0B9E' to "ny",
        '\u0B9F' to "t", '\u0BA3' to "n", '\u0BA4' to "th", '\u0BA8' to "n", '\u0BA9' to "n",
        '\u0BAA' to "p", '\u0BAE' to "m", '\u0BAF' to "y", '\u0BB0' to "r", '\u0BB1' to "r",
        '\u0BB2' to "l", '\u0BB3' to "l", '\u0BB4' to "zh", '\u0BB5' to "v", '\u0BB6' to "sh",
        '\u0BB7' to "sh", '\u0BB8' to "s", '\u0BB9' to "h",
    )

    private val tamilVowels = mapOf(
        '\u0B85' to "a", '\u0B86' to "aa", '\u0B87' to "i", '\u0B88' to "ee",
        '\u0B89' to "u", '\u0B8A' to "oo", '\u0B8E' to "e", '\u0B8F' to "ee",
        '\u0B90' to "ai", '\u0B92' to "o", '\u0B93' to "oo", '\u0B94' to "au",
        '\u0BBE' to "aa", '\u0BBF' to "i", '\u0BC0' to "ee", '\u0BC1' to "u",
        '\u0BC2' to "oo", '\u0BC6' to "e", '\u0BC7' to "ee", '\u0BC8' to "ai",
        '\u0BCA' to "o", '\u0BCB' to "oo", '\u0BCC' to "au", '\u0BCD' to "",
    )

    private val malayalamConsonants = mapOf(
        '\u0D15' to "k", '\u0D16' to "kh", '\u0D17' to "g", '\u0D18' to "gh", '\u0D19' to "ng",
        '\u0D1A' to "ch", '\u0D1B' to "chh", '\u0D1C' to "j", '\u0D1D' to "jh", '\u0D1E' to "ny",
        '\u0D1F' to "t", '\u0D20' to "th", '\u0D21' to "d", '\u0D22' to "dh", '\u0D23' to "n",
        '\u0D24' to "th", '\u0D25' to "th", '\u0D26' to "d", '\u0D27' to "dh", '\u0D28' to "n",
        '\u0D2A' to "p", '\u0D2B' to "ph", '\u0D2C' to "b", '\u0D2D' to "bh", '\u0D2E' to "m",
        '\u0D2F' to "y", '\u0D30' to "r", '\u0D31' to "r", '\u0D32' to "l", '\u0D33' to "l",
        '\u0D34' to "zh", '\u0D35' to "v", '\u0D36' to "sh", '\u0D37' to "sh", '\u0D38' to "s",
        '\u0D39' to "h", '\u0D7A' to "n", '\u0D7B' to "n", '\u0D7C' to "r", '\u0D7D' to "l", '\u0D7E' to "l",
    )

    private val malayalamVowels = mapOf(
        '\u0D05' to "a", '\u0D06' to "aa", '\u0D07' to "i", '\u0D08' to "ee",
        '\u0D09' to "u", '\u0D0A' to "oo", '\u0D0B' to "ri", '\u0D0E' to "e",
        '\u0D0F' to "ee", '\u0D10' to "ai", '\u0D12' to "o", '\u0D13' to "oo", '\u0D14' to "au",
        '\u0D3E' to "aa", '\u0D3F' to "i", '\u0D40' to "ee", '\u0D41' to "u",
        '\u0D42' to "oo", '\u0D43' to "ri", '\u0D46' to "e", '\u0D47' to "ee",
        '\u0D48' to "ai", '\u0D4A' to "o", '\u0D4B' to "oo", '\u0D4C' to "au",
        '\u0D4D' to "", '\u0D02' to "m", '\u0D03' to "h",
    )

    private val kana = mapOf(
        'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
        'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
        'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
        'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
        'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
        'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
        'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
        'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
        'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
        'わ' to "wa", 'を' to "o", 'ん' to "n",
        'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
        'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
        'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
        'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
        'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
        'っ' to "",
        'ア' to "a", 'イ' to "i", 'ウ' to "u", 'エ' to "e", 'オ' to "o",
        'カ' to "ka", 'キ' to "ki", 'ク' to "ku", 'ケ' to "ke", 'コ' to "ko",
        'サ' to "sa", 'シ' to "shi", 'ス' to "su", 'セ' to "se", 'ソ' to "so",
        'タ' to "ta", 'チ' to "chi", 'ツ' to "tsu", 'テ' to "te", 'ト' to "to",
        'ナ' to "na", 'ニ' to "ni", 'ヌ' to "nu", 'ネ' to "ne", 'ノ' to "no",
        'ハ' to "ha", 'ヒ' to "hi", 'フ' to "fu", 'ヘ' to "he", 'ホ' to "ho",
        'マ' to "ma", 'ミ' to "mi", 'ム' to "mu", 'メ' to "me", 'モ' to "mo",
        'ヤ' to "ya", 'ユ' to "yu", 'ヨ' to "yo",
        'ラ' to "ra", 'リ' to "ri", 'ル' to "ru", 'レ' to "re", 'ロ' to "ro",
        'ワ' to "wa", 'ヲ' to "o", 'ン' to "n",
        'ガ' to "ga", 'ギ' to "gi", 'グ' to "gu", 'ゲ' to "ge", 'ゴ' to "go",
        'ザ' to "za", 'ジ' to "ji", 'ズ' to "zu", 'ゼ' to "ze", 'ゾ' to "zo",
        'ダ' to "da", 'ヂ' to "ji", 'ヅ' to "zu", 'デ' to "de", 'ド' to "do",
        'バ' to "ba", 'ビ' to "bi", 'ブ' to "bu", 'ベ' to "be", 'ボ' to "bo",
        'パ' to "pa", 'ピ' to "pi", 'プ' to "pu", 'ペ' to "pe", 'ポ' to "po",
        'ッ' to "", 'ー' to "-",
    )

    private val arabic = mapOf(
        '\u0621' to "'", '\u0622' to "aa", '\u0623' to "a", '\u0624' to "u", '\u0625' to "i",
        '\u0626' to "y", '\u0627' to "a", '\u0628' to "b", '\u0629' to "a", '\u062A' to "t",
        '\u062B' to "th", '\u062C' to "j", '\u062D' to "h", '\u062E' to "kh", '\u062F' to "d",
        '\u0630' to "dh", '\u0631' to "r", '\u0632' to "z", '\u0633' to "s", '\u0634' to "sh",
        '\u0635' to "s", '\u0636' to "d", '\u0637' to "t", '\u0638' to "z", '\u0639' to "'",
        '\u063A' to "gh", '\u0640' to "", '\u0641' to "f", '\u0642' to "q", '\u0643' to "k",
        '\u0644' to "l", '\u0645' to "m", '\u0646' to "n", '\u0647' to "h", '\u0648' to "w",
        '\u0649' to "a", '\u064A' to "y",
        // Persian/Urdu/extended Arabic letters commonly used in songs
        '\u067E' to "p", '\u0686' to "ch", '\u0698' to "zh", '\u06AF' to "g", '\u06A9' to "k",
        '\u06CC' to "y",
        // Arabic short vowel diacritics (harakat)
        '\u064B' to "an", '\u064C' to "un", '\u064D' to "in", '\u064E' to "a",
        '\u064F' to "u", '\u0650' to "i", '\u0651' to "", '\u0652' to "",
        '\u0670' to "a",
    )

    private val hangulLead = arrayOf("g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h")
    private val hangulVowel = arrayOf("a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i")
    private val hangulTail = arrayOf("", "k", "k", "k", "n", "n", "n", "t", "l", "l", "l", "l", "l", "l", "l", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t")

    /** Returns a romanized version of [input] if it contains supported non-Latin scripts. */
    fun romanize(input: String): String {
        if (input.isBlank()) return input
        val out = StringBuilder(input.length * 2)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                // Hangul syllables
                ch in '\uAC00'..'\uD7A3' -> {
                    val code = ch.code - 0xAC00
                    val lead = code / 588
                    val vowel = (code % 588) / 28
                    val tail = code % 28
                    out.append(hangulLead[lead]).append(hangulVowel[vowel]).append(hangulTail[tail])
                }
                // Devanagari consonant + optional vowel sign / halant
                ch in devanagariConsonants -> {
                    out.append(devanagariConsonants[ch])
                    val next = input.getOrNull(i + 1)
                    if (next == null || next !in devanagariVowels) {
                        if (next != null && next in devanagariConsonants) out.append('a')
                    }
                }
                ch in devanagariVowels -> out.append(devanagariVowels[ch])
                // Tamil consonant + optional vowel sign / pulli
                ch in tamilConsonants -> {
                    out.append(tamilConsonants[ch])
                    val next = input.getOrNull(i + 1)
                    if (next == null || next !in tamilVowels) {
                        if (next != null && next in tamilConsonants) out.append('a')
                    }
                }
                ch in tamilVowels -> out.append(tamilVowels[ch])
                // Malayalam consonant + optional vowel sign / virama
                ch in malayalamConsonants -> {
                    out.append(malayalamConsonants[ch])
                    val next = input.getOrNull(i + 1)
                    if (next == null || next !in malayalamVowels) {
                        if (next != null && next in malayalamConsonants) out.append('a')
                    }
                }
                ch in malayalamVowels -> out.append(malayalamVowels[ch])
                // Arabic script
                ch in arabic -> out.append(arabic[ch])
                // Kana
                ch in kana -> out.append(kana[ch])
                // Cyrillic
                ch.lowercaseChar() in cyrillic -> {
                    val mapped = cyrillic[ch.lowercaseChar()].orEmpty()
                    out.append(if (ch.isUpperCase()) mapped.replaceFirstChar { it.uppercase() } else mapped)
                }
                // Greek
                ch.lowercaseChar() in greek -> {
                    val mapped = greek[ch.lowercaseChar()].orEmpty()
                    out.append(if (ch.isUpperCase()) mapped.replaceFirstChar { it.uppercase() } else mapped)
                }
                else -> out.append(ch)
            }
            i++
        }
        return out.toString()
    }
}
