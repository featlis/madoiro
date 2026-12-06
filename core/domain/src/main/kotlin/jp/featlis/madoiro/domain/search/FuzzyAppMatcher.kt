package jp.featlis.madoiro.domain.search

import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.MatchKind
import jp.featlis.madoiro.domain.model.MatchedAppResult
import kotlin.math.abs

/**
 * Bilingual (Japanese + English/Romaji) fuzzy matcher implementing Plan v2 scoring tiers.
 */
object FuzzyAppMatcher {

    private const val SCORE_EXACT = 1000
    private const val SCORE_PREFIX = 850
    private const val SCORE_WORD_START = 700
    private const val SCORE_SUBSTRING = 500
    private const val SCORE_SUBSEQUENCE_BASE = 300
    private const val SCORE_SUBSEQUENCE_MIN = 220
    private const val SCORE_FUZZY = 200
    private const val DAKUTEN_PENALTY = 20
    private const val FAVORITE_TIE_BONUS = 20

    fun search(
        query: String,
        apps: List<AppEntry>,
        includeHidden: Boolean = false,
    ): List<MatchedAppResult> {
        val queryForms = JapaneseNormalizer.normalize(query)
        if (queryForms.compact.isEmpty()) return emptyList()

        val queryExactCandidates = buildList {
            add(queryForms.rawLower)
            add(queryForms.compact)
            add(queryForms.hiragana)
            add(queryForms.contracted)
        }.filter { it.isNotEmpty() }.distinct()

        val queryDakutenCandidates = listOf(queryForms.dakutenFree)
            .filter { it.isNotEmpty() }

        return apps
            .asSequence()
            .filter { includeHidden || !it.isHidden }
            .mapNotNull { app ->
                scoreApp(app, queryForms, queryExactCandidates, queryDakutenCandidates)
            }
            .sortedWith(
                compareByDescending<MatchedAppResult> {
                    it.score + if (it.app.isFavorite) FAVORITE_TIE_BONUS else 0
                }
                    .thenByDescending { it.app.launchCount }
                    .thenBy { it.app.label.length }
                    .thenBy { it.app.label },
            )
            .toList()
    }

    private fun scoreApp(
        app: AppEntry,
        queryForms: NormalizedForms,
        queryExactCandidates: List<String>,
        queryDakutenCandidates: List<String>,
    ): MatchedAppResult? {
        val targetFormsList = buildList {
            add(JapaneseNormalizer.normalize(app.label))
            val dictReading = BuiltinAliasDictionary.readingForLabel(app.label)
            if (dictReading != null) {
                add(JapaneseNormalizer.normalize(dictReading))
            }
            val hint = app.readingHint
            if (!hint.isNullOrBlank() && hint != dictReading) {
                add(JapaneseNormalizer.normalize(hint))
            }
            BuiltinAliasDictionary.aliasesFor(app.label, app.appKey.packageName).forEach { alias ->
                add(JapaneseNormalizer.normalize(alias))
            }
        }

        var bestScore = -1
        var bestKind: MatchKind? = null

        fun consider(score: Int, kind: MatchKind) {
            if (score > bestScore) {
                bestScore = score
                bestKind = kind
            }
        }

        for (target in targetFormsList) {
            val targetExactForms = listOf(
                target.rawLower,
                target.compact,
                target.hiragana,
                target.contracted,
            ).filter { it.isNotEmpty() }.distinct()

            val targetTokenForms = target.tokens
                .flatMap { token ->
                    val nf = JapaneseNormalizer.normalize(token)
                    listOf(nf.rawLower, nf.compact, nf.hiragana, nf.contracted)
                }
                .filter { it.isNotEmpty() }
                .distinct()

            evaluateCandidateSet(
                queries = queryExactCandidates,
                targets = targetExactForms,
                targetTokens = targetTokenForms,
                penalty = 0,
                onMatch = ::consider,
            )

            val targetTokenDakutenFree = target.tokens
                .map { JapaneseNormalizer.normalize(it).dakutenFree }
                .filter { it.isNotEmpty() }
                .distinct()

            evaluateCandidateSet(
                queries = queryDakutenCandidates,
                targets = listOf(target.dakutenFree).filter { it.isNotEmpty() },
                targetTokens = targetTokenDakutenFree,
                penalty = DAKUTEN_PENALTY,
                onMatch = ::consider,
            )
        }

        val kind = bestKind ?: return null
        return MatchedAppResult(app = app, score = bestScore, matchKind = kind)
    }

    private inline fun evaluateCandidateSet(
        queries: List<String>,
        targets: List<String>,
        targetTokens: List<String>,
        penalty: Int,
        onMatch: (Int, MatchKind) -> Unit,
    ) {
        for (q in queries) {
            for (t in targets) {
                if (t == q) {
                    onMatch(SCORE_EXACT - penalty, MatchKind.EXACT)
                    continue
                }
                if (t.startsWith(q)) {
                    onMatch(SCORE_PREFIX - penalty, MatchKind.PREFIX)
                    continue
                }
                if (targetTokens.any { it.startsWith(q) }) {
                    onMatch(SCORE_WORD_START - penalty, MatchKind.WORD_START)
                    continue
                }
                if (t.contains(q)) {
                    onMatch(SCORE_SUBSTRING - penalty, MatchKind.SUBSTRING)
                    continue
                }
                if (q.length >= 2 && t.length >= q.length) {
                    val gap = subsequenceGap(q, t)
                    if (gap != null) {
                        val subseqScore = (SCORE_SUBSEQUENCE_BASE - gap).coerceAtLeast(SCORE_SUBSEQUENCE_MIN)
                        onMatch(subseqScore - penalty, MatchKind.SUBSEQUENCE)
                        continue
                    }
                }
                if (q.length >= 3 && t.length >= 3) {
                    val maxDist = if (q.length >= 4 && t.length >= 4) 2 else 1
                    if (abs(q.length - t.length) <= maxDist && levenshteinWithin(q, t, maxDist)) {
                        onMatch(SCORE_FUZZY - penalty, MatchKind.FUZZY)
                    }
                }
            }
        }
    }

    /**
     * Returns the total skipped-character gap for an ordered subsequence match, or null if not a subsequence.
     */
    private fun subsequenceGap(query: String, target: String): Int? {
        var qi = 0
        var firstMatchIdx = -1
        var lastMatchIdx = -1
        for (ti in target.indices) {
            if (target[ti] == query[qi]) {
                if (firstMatchIdx == -1) firstMatchIdx = ti
                lastMatchIdx = ti
                qi++
                if (qi == query.length) {
                    val span = lastMatchIdx - firstMatchIdx + 1
                    return span - query.length
                }
            }
        }
        return null
    }

    private fun levenshteinWithin(a: String, b: String, maxDistance: Int): Boolean {
        val n = a.length
        val m = b.length
        if (abs(n - m) > maxDistance) return false

        var prev = IntArray(m + 1) { it }
        var curr = IntArray(m + 1)
        for (i in 1..n) {
            curr[0] = i
            var rowMin = curr[0]
            val ca = a[i - 1]
            for (j in 1..m) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    prev[j] + 1,
                    curr[j - 1] + 1,
                    prev[j - 1] + cost,
                )
                if (curr[j] < rowMin) rowMin = curr[j]
            }
            if (rowMin > maxDistance) return false
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[m] <= maxDistance
    }
}
