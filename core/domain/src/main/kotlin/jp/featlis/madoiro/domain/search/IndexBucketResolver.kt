package jp.featlis.madoiro.domain.search

import java.text.Normalizer

/**
 * Maps an app label (and optional reading hint) to the drawer index rail bucket:
 * あ, か, さ, た, な, は, ま, や, ら, わ, A..Z, or #.
 */
object IndexBucketResolver {

    val ORDERED_BUCKETS: List<String> =
        listOf("あ", "か", "さ", "た", "な", "は", "ま", "や", "ら", "わ") +
            ('A'..'Z').map { it.toString() } +
            "#"

    private val BUCKET_ORDER_MAP: Map<String, Int> =
        ORDERED_BUCKETS.withIndex().associate { (index, bucket) -> bucket to index }

    private val FOLD_TO_GOJUON_HEAD: Map<Char, Char> = mapOf(
        'が' to 'か', 'ぎ' to 'き', 'ぐ' to 'く', 'げ' to 'け', 'ご' to 'こ',
        'ざ' to 'さ', 'じ' to 'し', 'ず' to 'す', 'ぜ' to 'せ', 'ぞ' to 'そ',
        'だ' to 'た', 'ぢ' to 'た', 'づ' to 'つ', 'で' to 'て', 'ど' to 'と',
        'ば' to 'は', 'び' to 'ひ', 'ぶ' to 'ふ', 'べ' to 'へ', 'ぼ' to 'ほ',
        'ぱ' to 'は', 'ぴ' to 'ひ', 'ぷ' to 'ふ', 'ぺ' to 'へ', 'ぽ' to 'ほ',
        'ゔ' to 'あ',
        'ぁ' to 'あ', 'ぃ' to 'い', 'ぅ' to 'う', 'ぇ' to 'え', 'ぉ' to 'お',
        'ゃ' to 'や', 'ゅ' to 'ゆ', 'ょ' to 'よ',
        'っ' to 'た',
        'ゎ' to 'わ',
    )

    fun resolveBucket(label: String, readingHint: String? = null): String {
        val preferredSource = BuiltinAliasDictionary.readingForLabel(label)
            ?: readingHint?.takeIf { it.isNotBlank() }
            ?: label

        val nfkc = Normalizer.normalize(preferredSource, Normalizer.Form.NFKC).trim()
        if (nfkc.isEmpty()) return "#"

        val hiragana = JapaneseNormalizer.katakanaToHiragana(nfkc)
        val firstRaw = hiragana.first()
        val folded = FOLD_TO_GOJUON_HEAD[firstRaw] ?: firstRaw

        return when (folded) {
            'あ', 'い', 'う', 'え', 'お' -> "あ"
            'か', 'き', 'く', 'け', 'こ' -> "か"
            'さ', 'し', 'す', 'せ', 'そ' -> "さ"
            'た', 'ち', 'つ', 'て', 'と' -> "た"
            'な', 'に', 'ぬ', 'ね', 'の' -> "な"
            'は', 'ひ', 'ふ', 'へ', 'ほ' -> "は"
            'ま', 'み', 'む', 'め', 'も' -> "ま"
            'や', 'ゆ', 'よ' -> "や"
            'ら', 'り', 'る', 'れ', 'ろ' -> "ら"
            'わ', 'ゐ', 'ゑ', 'を', 'ん' -> "わ"
            in 'a'..'z' -> folded.uppercaseChar().toString()
            in 'A'..'Z' -> folded.toString()
            else -> "#"
        }
    }

    fun bucketOrder(bucket: String): Int = BUCKET_ORDER_MAP[bucket] ?: (ORDERED_BUCKETS.size - 1)
}
