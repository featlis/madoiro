package jp.featlis.madoiro.domain.search

import java.text.Normalizer
import java.util.Locale

data class NormalizedForms(
    val rawLower: String,
    val compact: String,
    val tokens: List<String>,
    val hiragana: String,
    val contracted: String,
    val dakutenFree: String,
)

/**
 * Pure-Kotlin Japanese & ASCII text normalizer for launcher search and bucket resolution.
 *
 * Pipeline: NFKC + lowercase -> token/compact extraction -> Katakana/Romaji to Hiragana ->
 * long-vowel contraction -> dakuten/handakuten stripping.
 */
object JapaneseNormalizer {

    private val COMPACT_STRIP_REGEX = Regex("[\\s\\p{P}\\p{S}\\uFE0F\\u200D]+")
    private val TOKEN_SPLIT_REGEX = COMPACT_STRIP_REGEX
    private val N_APOSTROPHE_REGEX = Regex("n['’](?=[aiueoy]|[^a-z]|$)")

    private val ROMAJI_TABLE: Map<String, String> = mapOf(
        // 3-char / 4-char Hepburn & Kunrei combos
        "xtsu" to "っ",
        "ltsu" to "っ",
        "tsu" to "つ",
        "dzu" to "づ",
        "sha" to "しゃ",
        "shi" to "し",
        "shu" to "しゅ",
        "she" to "しぇ",
        "sho" to "しょ",
        "sya" to "しゃ",
        "syu" to "しゅ",
        "syo" to "しょ",
        "cha" to "ちゃ",
        "chi" to "ち",
        "chu" to "ちゅ",
        "che" to "ちぇ",
        "cho" to "ちょ",
        "tya" to "ちゃ",
        "tyu" to "ちゅ",
        "tyo" to "ちょ",
        "cya" to "ちゃ",
        "cyu" to "ちゅ",
        "cyo" to "ちょ",
        "jya" to "じゃ",
        "jyu" to "じゅ",
        "jyo" to "じょ",
        "zya" to "じゃ",
        "zyu" to "じゅ",
        "zyo" to "じょ",
        "dya" to "ぢゃ",
        "dyu" to "ぢゅ",
        "dyo" to "ぢょ",
        "kya" to "きゃ",
        "kyu" to "きゅ",
        "kyo" to "きょ",
        "gya" to "ぎゃ",
        "gyu" to "ぎゅ",
        "gyo" to "ぎょ",
        "nya" to "にゃ",
        "nyu" to "にゅ",
        "nyo" to "にょ",
        "hya" to "ひゃ",
        "hyu" to "ひゅ",
        "hyo" to "ひょ",
        "bya" to "びゃ",
        "byu" to "びゅ",
        "byo" to "びょ",
        "pya" to "ぴゃ",
        "pyu" to "ぴゅ",
        "pyo" to "ぴょ",
        "mya" to "みゃ",
        "myu" to "みゅ",
        "myo" to "みょ",
        "rya" to "りゃ",
        "ryu" to "りゅ",
        "ryo" to "りょ",
        "xya" to "ゃ",
        "xyu" to "ゅ",
        "xyo" to "ょ",
        "lya" to "ゃ",
        "lyu" to "ゅ",
        "lyo" to "ょ",
        "xwa" to "ゎ",
        "lwa" to "ゎ",
        "thi" to "てぃ",
        "dhi" to "でぃ",
        // 2-char combos
        "tu" to "つ",
        "si" to "し",
        "ti" to "ち",
        "fu" to "ふ",
        "hu" to "ふ",
        "ji" to "じ",
        "zi" to "じ",
        "di" to "ぢ",
        "du" to "づ",
        "ja" to "じゃ",
        "ju" to "じゅ",
        "je" to "じぇ",
        "jo" to "じょ",
        "fa" to "ふぁ",
        "fi" to "ふぃ",
        "fe" to "ふぇ",
        "fo" to "ふぉ",
        "va" to "ゔぁ",
        "vi" to "ゔぃ",
        "vu" to "ゔ",
        "ve" to "ゔぇ",
        "vo" to "ゔぉ",
        "wi" to "うぃ",
        "we" to "うぇ",
        "xtu" to "っ",
        "ltu" to "っ",
        "xa" to "ぁ",
        "xi" to "ぃ",
        "xu" to "ぅ",
        "xe" to "ぇ",
        "xo" to "ぉ",
        "la" to "ぁ",
        "li" to "ぃ",
        "lu" to "ぅ",
        "le" to "ぇ",
        "lo" to "ぉ",
        // Standard gojuon rows
        "ka" to "か", "ki" to "き", "ku" to "く", "ke" to "け", "ko" to "こ",
        "ga" to "が", "gi" to "ぎ", "gu" to "ぐ", "ge" to "げ", "go" to "ご",
        "sa" to "さ", "su" to "す", "se" to "せ", "so" to "そ",
        "za" to "ざ", "zu" to "ず", "ze" to "ぜ", "zo" to "ぞ",
        "ta" to "た", "te" to "て", "to" to "と",
        "da" to "だ", "de" to "で", "do" to "ど",
        "na" to "な", "ni" to "に", "nu" to "ぬ", "ne" to "ね", "no" to "の",
        "ha" to "は", "hi" to "ひ", "he" to "へ", "ho" to "ほ",
        "ba" to "ば", "bi" to "び", "bu" to "ぶ", "be" to "べ", "bo" to "ぼ",
        "pa" to "ぱ", "pi" to "ぴ", "pu" to "ぷ", "pe" to "ぺ", "po" to "ぽ",
        "ma" to "ま", "mi" to "み", "mu" to "む", "me" to "め", "mo" to "も",
        "ya" to "や", "yu" to "ゆ", "yo" to "よ",
        "ra" to "ら", "ri" to "り", "ru" to "る", "re" to "れ", "ro" to "ろ",
        "wa" to "わ", "wo" to "を",
        // Single vowels
        "a" to "あ", "i" to "い", "u" to "う", "e" to "え", "o" to "お",
    )

    private val LABIAL_CONSONANTS = setOf('b', 'p', 'm')

    private val SOKUON_CONSONANTS = setOf(
        'k', 't', 's', 'p', 'c', 'f', 'g', 'b', 'd', 'z', 'j', 'r',
    )

    private val VOWEL_OR_Y = setOf('a', 'i', 'u', 'e', 'o', 'y')

    private val DAKUTEN_MAP: Map<Char, Char> = mapOf(
        'が' to 'か', 'ぎ' to 'き', 'ぐ' to 'く', 'げ' to 'け', 'ご' to 'こ',
        'ざ' to 'さ', 'じ' to 'し', 'ず' to 'す', 'ぜ' to 'せ', 'ぞ' to 'そ',
        'だ' to 'た', 'ぢ' to 'ち', 'づ' to 'つ', 'で' to 'て', 'ど' to 'と',
        'ば' to 'は', 'び' to 'ひ', 'ぶ' to 'ふ', 'べ' to 'へ', 'ぼ' to 'ほ',
        'ぱ' to 'は', 'ぴ' to 'ひ', 'ぷ' to 'ふ', 'ぺ' to 'へ', 'ぽ' to 'ほ',
        'ゔ' to 'う',
        'ゞ' to 'ゝ',
    )

    private val KANA_VOWEL_ROW: Map<Char, Char> = buildMap {
        val aRow = "あかさたなはまやらわがざだばぱぁゃゎ"
        val iRow = "いきしちにひみりゐぎじぢびぴぃ"
        val uRow = "うくすつぬふむゆるぐずづぶぷゔぅゅ"
        val eRow = "えけせてねへめれゑげぜでべぺぇ"
        val oRow = "おこそとのほもよろをごぞどぼぽぉょ"
        aRow.forEach { put(it, 'a') }
        iRow.forEach { put(it, 'i') }
        uRow.forEach { put(it, 'u') }
        eRow.forEach { put(it, 'e') }
        oRow.forEach { put(it, 'o') }
    }

    fun normalize(input: String): NormalizedForms {
        val nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC)
        val rawLower = Normalizer.normalize(nfkc, Normalizer.Form.NFC)
            .lowercase(Locale.ROOT)
            .trim()
        val rawHatsuonPrepped = rawLower.replace(N_APOSTROPHE_REGEX, "ん")
        val tokens = rawHatsuonPrepped
            .split(TOKEN_SPLIT_REGEX)
            .filter { it.isNotBlank() }
        val compact = rawLower.replace(COMPACT_STRIP_REGEX, "")
        val kanaSource = rawHatsuonPrepped.replace(COMPACT_STRIP_REGEX, "")
        val kanaFromKatakana = katakanaToHiragana(kanaSource)
        val hiragana = romajiToHiragana(kanaFromKatakana)
        val contracted = contractLongVowels(hiragana)
        val dakutenFree = stripDakuten(contracted)
        return NormalizedForms(
            rawLower = rawLower,
            compact = compact,
            tokens = tokens,
            hiragana = hiragana,
            contracted = contracted,
            dakutenFree = dakutenFree,
        )
    }

    fun katakanaToHiragana(input: String): String {
        if (input.isEmpty()) return input
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFC)
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            when (ch) {
                // Only convert standard Katakana block (ァ..ヶ); leave ー, ・, ヽ, ヾ, ヷ..ヺ untouched.
                in '\u30A1'..'\u30F6' -> sb.append((ch.code - 0x60).toChar())
                '\u30FD' -> sb.append('\u309D')
                '\u30FE' -> sb.append('\u309E')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Converts pure ASCII letter spans inside [input] into Hiragana using Hepburn & Kunrei rules.
     * Existing Japanese kana/kanji and digits pass through untouched.
     */
    fun romajiToHiragana(input: String): String {
        if (input.isEmpty()) return input
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch !in 'a'..'z') {
                out.append(ch)
                i++
                continue
            }

            // Hatsuon: n', nn (+ vowel/y -> ん + 1 step so anna -> あんな), or single n before non-vowel/EOS
            if (ch == 'n') {
                val next = input.getOrNull(i + 1)
                if (next == '\'' || next == '’') {
                    out.append('ん')
                    i += 2
                    continue
                }
                if (next == 'n') {
                    val afterNext = input.getOrNull(i + 2)
                    out.append('ん')
                    i += if (afterNext != null && afterNext in VOWEL_OR_Y) 1 else 2
                    continue
                }
                if (next == null || (next !in 'a'..'z') || next !in VOWEL_OR_Y) {
                    out.append('ん')
                    i++
                    continue
                }
            }

            val next = input.getOrNull(i + 1)

            // Syllabic m before labial consonants (b/p/m): shimbun -> しんぶん, tempura -> てんぷら
            if (ch == 'm' && next != null && next in LABIAL_CONSONANTS) {
                out.append('ん')
                i++
                continue
            }

            // Sokuon: doubled non-n consonant (kk, tt, ss, pp, etc.) or tch
            if (next != null && ch in SOKUON_CONSONANTS && (next == ch || (ch == 't' && input.startsWith("tch", i)))) {
                out.append('っ')
                i++
                continue
            }

            // Long vowel 'oh' when h is not starting a ha/hi/hu/he/ho/hy syllable (e.g. ohta -> おーた, ohsaka -> おーさか)
            if (ch == 'o' && next == 'h') {
                val afterNext = input.getOrNull(i + 2)
                if (afterNext == null || afterNext !in 'a'..'z' || afterNext !in VOWEL_OR_Y) {
                    out.append("おー")
                    i += 2
                    continue
                }
            }

            var matched = false
            for (len in 4 downTo 1) {
                if (i + len <= input.length) {
                    val slice = input.substring(i, i + len)
                    val kana = ROMAJI_TABLE[slice]
                    if (kana != null) {
                        out.append(kana)
                        i += len
                        matched = true
                        break
                    }
                }
            }
            if (!matched) {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }

    /**
     * Collapses long-vowel markers (`ー`) and redundant lengthening vowels matching the previous
     * kana's vowel row so `ゆーちゅーぶ` == `ゆうちゅうぶ` and `めーる` == `めいる`.
     */
    fun contractLongVowels(hiragana: String): String {
        if (hiragana.isEmpty()) return hiragana
        val out = StringBuilder(hiragana.length)
        var lastVowelRow: Char? = null
        for (ch in hiragana) {
            if (ch == 'ー') {
                continue
            }
            val shouldDrop = when (ch) {
                'あ' -> lastVowelRow == 'a'
                'い' -> lastVowelRow == 'i' || lastVowelRow == 'e'
                'う' -> lastVowelRow == 'u' || lastVowelRow == 'o'
                'え' -> lastVowelRow == 'e'
                'お' -> lastVowelRow == 'o'
                else -> false
            }
            if (shouldDrop) {
                continue
            }
            out.append(ch)
            lastVowelRow = KANA_VOWEL_ROW[ch]
        }
        return out.toString()
    }

    fun stripDakuten(input: String): String {
        if (input.isEmpty()) return input
        val nfc = Normalizer.normalize(input, Normalizer.Form.NFC)
        val sb = StringBuilder(nfc.length)
        for (ch in nfc) {
            if (ch == '\u3099' || ch == '\u309A') continue
            sb.append(DAKUTEN_MAP[ch] ?: ch)
        }
        return sb.toString()
    }
}
