package jp.featlis.madoiro.domain.search

import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.MatchKind
import jp.featlis.madoiro.domain.model.MatchedAppResult
import kotlin.math.abs

enum class CandidateSource {
    LABEL,
    ALIAS,
    PACKAGE,
}

class SearchIndex internal constructor(
    internal val entries: List<FuzzyAppMatcher.PreparedAppEntry>,
)

/**
 * Bilingual (Japanese + English/Romaji) fuzzy matcher implementing Plan v2 scoring tiers.
 */
object FuzzyAppMatcher {

    private const val SCORE_EXACT = 1000
    private const val SCORE_PREFIX = 850
    private const val SCORE_WORD_START = 700
    private const val SCORE_MULTI_WORD_MATCH = 780
    private const val SCORE_SUBSTRING = 500
    private const val SCORE_SUBSEQUENCE_BASE = 300
    private const val SCORE_SUBSEQUENCE_MIN = 220
    private const val SCORE_FUZZY = 200
    private const val DAKUTEN_PENALTY = 20
    private const val CONTRACTED_PENALTY = 30
    private const val ALIAS_PENALTY = 15
    private const val PACKAGE_PENALTY = 45
    private const val FAVORITE_TIE_BONUS = 10

    private val GENERIC_PACKAGE_SEGMENTS = setOf(
        "com", "org", "net", "app", "apps", "android", "google", "jp", "co", "ne", "example", "main", "ui",
    )

    internal data class PreparedCandidate(
        val source: CandidateSource,
        val baseExactForms: List<String>,
        val contractedExactForms: List<String>,
        val dakutenFreeForms: List<String>,
        val tokenBaseForms: List<String>,
        val tokenContractedForms: List<String>,
        val tokenDakutenFreeForms: List<String>,
    )

    internal data class PreparedAppEntry(
        val app: AppEntry,
        val candidates: List<PreparedCandidate>,
    )

    fun buildIndex(apps: List<AppEntry>): SearchIndex {
        val entries = apps.map { prepareEntry(it) }
        return SearchIndex(entries)
    }

    fun search(
        query: String,
        apps: List<AppEntry>,
        includeHidden: Boolean = false,
    ): List<MatchedAppResult> = search(query, buildIndex(apps), includeHidden)

    fun search(
        query: String,
        index: SearchIndex,
        includeHidden: Boolean = false,
    ): List<MatchedAppResult> {
        val queryForms = JapaneseNormalizer.normalize(query)
        if (queryForms.compact.isEmpty()) return emptyList()

        val queryBaseCandidates = listOf(
            queryForms.rawLower,
            queryForms.compact,
            queryForms.hiragana,
        ).filter { it.isNotEmpty() }.distinct()

        val queryContractedCandidates = listOf(queryForms.contracted)
            .filter { it.isNotEmpty() && it !in queryBaseCandidates }

        val queryDakutenCandidates = listOf(queryForms.dakutenFree)
            .filter { it.isNotEmpty() }

        val preparedQueryTokens = if (queryForms.tokens.size >= 2) {
            queryForms.tokens.map { JapaneseNormalizer.normalize(it) }
        } else {
            emptyList()
        }

        return index.entries
            .asSequence()
            .filter { includeHidden || !it.app.isHidden }
            .mapNotNull { entry ->
                scoreEntry(
                    entry = entry,
                    queryBaseCandidates = queryBaseCandidates,
                    queryContractedCandidates = queryContractedCandidates,
                    queryDakutenCandidates = queryDakutenCandidates,
                    queryTokens = preparedQueryTokens,
                )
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

    private fun prepareEntry(app: AppEntry): PreparedAppEntry {
        val seenPrimaryStrings = HashSet<String>()
        val candidates = ArrayList<PreparedCandidate>(8)

        fun addCandidate(rawText: String, source: CandidateSource, forms: NormalizedForms? = null) {
            if (rawText.isBlank()) return
            val nf = forms ?: JapaneseNormalizer.normalize(rawText)
            if (nf.compact.isEmpty() && nf.hiragana.isEmpty()) return

            val baseExact = listOf(nf.rawLower, nf.compact, nf.hiragana)
                .filter { it.isNotEmpty() }
                .distinct()
            val contractedExact = listOf(nf.contracted)
                .filter { it.isNotEmpty() && it !in baseExact }
            val dakutenFree = listOf(nf.dakutenFree)
                .filter { it.isNotEmpty() }

            val tokenNormalized = nf.tokens.map { token -> BuiltinAliasDictionary.normalizedFormFor(token) }
            val tokenBase = tokenNormalized
                .flatMap { listOf(it.rawLower, it.compact, it.hiragana) }
                .filter { it.isNotEmpty() }
                .distinct()
            val tokenContracted = tokenNormalized
                .map { it.contracted }
                .filter { it.isNotEmpty() && it !in tokenBase }
                .distinct()
            val tokenDakuten = tokenNormalized
                .map { it.dakutenFree }
                .filter { it.isNotEmpty() }
                .distinct()

            candidates.add(
                PreparedCandidate(
                    source = source,
                    baseExactForms = baseExact,
                    contractedExactForms = contractedExact,
                    dakutenFreeForms = dakutenFree,
                    tokenBaseForms = tokenBase,
                    tokenContractedForms = tokenContracted,
                    tokenDakutenFreeForms = tokenDakuten,
                ),
            )
        }

        addCandidate(app.label, CandidateSource.LABEL)
        seenPrimaryStrings.add(app.label)

        val dictReading = BuiltinAliasDictionary.readingForLabel(app.label)
        if (dictReading != null && seenPrimaryStrings.add(dictReading)) {
            addCandidate(dictReading, CandidateSource.LABEL, BuiltinAliasDictionary.normalizedFormFor(dictReading))
        }

        val hint = app.readingHint
        if (!hint.isNullOrBlank() && seenPrimaryStrings.add(hint)) {
            addCandidate(hint, CandidateSource.LABEL)
        }

        BuiltinAliasDictionary.aliasesFor(app.label, app.appKey.packageName).forEach { alias ->
            if (seenPrimaryStrings.add(alias)) {
                addCandidate(alias, CandidateSource.ALIAS, BuiltinAliasDictionary.normalizedFormFor(alias))
            }
        }

        val pkgTokens = app.appKey.packageName
            .split('.')
            .map { it.trim().lowercase() }
            .filter { it.length >= 3 && it !in GENERIC_PACKAGE_SEGMENTS }
            .distinct()
        if (pkgTokens.isNotEmpty()) {
            addCandidate(pkgTokens.joinToString(" "), CandidateSource.PACKAGE)
        }

        return PreparedAppEntry(app = app, candidates = candidates)
    }

    private fun scoreEntry(
        entry: PreparedAppEntry,
        queryBaseCandidates: List<String>,
        queryContractedCandidates: List<String>,
        queryDakutenCandidates: List<String>,
        queryTokens: List<NormalizedForms>,
    ): MatchedAppResult? {
        var bestScore = -1
        var bestKind: MatchKind? = null

        fun consider(score: Int, kind: MatchKind) {
            if (score > bestScore) {
                bestScore = score
                bestKind = kind
            }
        }

        for (candidate in entry.candidates) {
            val sourcePenalty = when (candidate.source) {
                CandidateSource.LABEL -> 0
                CandidateSource.ALIAS -> ALIAS_PENALTY
                CandidateSource.PACKAGE -> PACKAGE_PENALTY
            }

            // 1. Direct exact/base matching (no contraction penalty)
            evaluateCandidateSet(
                queries = queryBaseCandidates,
                targets = candidate.baseExactForms,
                targetTokens = candidate.tokenBaseForms,
                penalty = sourcePenalty,
                onMatch = ::consider,
            )

            // 2. Contracted long-vowel matching (-30 penalty so it never pollutes EXACT 1000 tier)
            if (queryContractedCandidates.isNotEmpty() || candidate.contractedExactForms.isNotEmpty()) {
                evaluateCandidateSet(
                    queries = queryBaseCandidates + queryContractedCandidates,
                    targets = candidate.contractedExactForms,
                    targetTokens = candidate.tokenContractedForms,
                    penalty = sourcePenalty + CONTRACTED_PENALTY,
                    onMatch = ::consider,
                )
                if (queryContractedCandidates.isNotEmpty()) {
                    evaluateCandidateSet(
                        queries = queryContractedCandidates,
                        targets = candidate.baseExactForms,
                        targetTokens = candidate.tokenBaseForms,
                        penalty = sourcePenalty + CONTRACTED_PENALTY,
                        onMatch = ::consider,
                    )
                }
            }

            // 3. Dakuten-insensitive matching (-20 penalty)
            evaluateCandidateSet(
                queries = queryDakutenCandidates,
                targets = candidate.dakutenFreeForms,
                targetTokens = candidate.tokenDakutenFreeForms,
                penalty = sourcePenalty + DAKUTEN_PENALTY,
                onMatch = ::consider,
            )
        }

        // 4. Order-independent multi-word matching (with 1-char typo tolerance across any word >= 3 chars)
        if (queryTokens.size >= 2) {
            scoreMultiWord(queryTokens, entry.candidates, ::consider)
        }

        val kind = bestKind ?: return null
        return MatchedAppResult(app = entry.app, score = bestScore, matchKind = kind)
    }

    private fun scoreMultiWord(
        queryTokens: List<NormalizedForms>,
        candidates: List<PreparedCandidate>,
        onMatch: (Int, MatchKind) -> Unit,
    ) {
        val eligible = candidates.filter { it.source != CandidateSource.PACKAGE }
        if (eligible.isEmpty()) return

        var worstTokenKind = MatchKind.WORD_START
        var totalPenalty = 0
        var maxSourcePenalty = 0

        for (qt in queryTokens) {
            val qForms = listOf(qt.rawLower, qt.compact, qt.hiragana).filter { it.isNotEmpty() }.distinct()
            val qContracted = qt.contracted.takeIf { it.isNotEmpty() && it !in qForms }
            val qDakuten = qt.dakutenFree.takeIf { it.isNotEmpty() }

            var bestTokenPenalty = Int.MAX_VALUE
            var bestTokenSourcePenalty = 0
            var bestTokenKind: MatchKind? = null

            for (cand in eligible) {
                val srcPenalty = if (cand.source == CandidateSource.ALIAS) ALIAS_PENALTY else 0

                fun testTokenList(tokens: List<String>, extraPenalty: Int) {
                    for (t in tokens) {
                        for (q in qForms) {
                            when {
                                t == q -> if (extraPenalty + srcPenalty < bestTokenPenalty + bestTokenSourcePenalty) {
                                    bestTokenPenalty = extraPenalty
                                    bestTokenSourcePenalty = srcPenalty
                                    bestTokenKind = MatchKind.WORD_START
                                }
                                t.startsWith(q) -> if (25 + extraPenalty + srcPenalty < bestTokenPenalty + bestTokenSourcePenalty) {
                                    bestTokenPenalty = 25 + extraPenalty
                                    bestTokenSourcePenalty = srcPenalty
                                    bestTokenKind = MatchKind.WORD_START
                                }
                                t.contains(q) -> if (140 + extraPenalty + srcPenalty < bestTokenPenalty + bestTokenSourcePenalty) {
                                    bestTokenPenalty = 140 + extraPenalty
                                    bestTokenSourcePenalty = srcPenalty
                                    bestTokenKind = MatchKind.SUBSTRING
                                }
                                q.length >= 3 && t.length >= 3 && abs(q.length - t.length) <= 1 && levenshteinWithin(q, t, 1) -> {
                                    if (280 + extraPenalty + srcPenalty < bestTokenPenalty + bestTokenSourcePenalty) {
                                        bestTokenPenalty = 280 + extraPenalty
                                        bestTokenSourcePenalty = srcPenalty
                                        bestTokenKind = MatchKind.FUZZY
                                    }
                                }
                            }
                        }
                    }
                }

                testTokenList(cand.tokenBaseForms, 0)
                if (cand.tokenContractedForms.isNotEmpty()) {
                    testTokenList(cand.tokenContractedForms, CONTRACTED_PENALTY)
                }
                if (qContracted != null) {
                    testTokenList(cand.tokenBaseForms + cand.tokenContractedForms, CONTRACTED_PENALTY)
                }
                if (qDakuten != null) {
                    for (t in cand.tokenDakutenFreeForms) {
                        val extra = DAKUTEN_PENALTY + srcPenalty
                        if (t == qDakuten && DAKUTEN_PENALTY + srcPenalty < bestTokenPenalty + bestTokenSourcePenalty) {
                            bestTokenPenalty = DAKUTEN_PENALTY
                            bestTokenSourcePenalty = srcPenalty
                            bestTokenKind = MatchKind.WORD_START
                        } else if (t.startsWith(qDakuten) && 25 + extra < bestTokenPenalty + bestTokenSourcePenalty) {
                            bestTokenPenalty = 25 + DAKUTEN_PENALTY
                            bestTokenSourcePenalty = srcPenalty
                            bestTokenKind = MatchKind.WORD_START
                        }
                    }
                }
            }

            if (bestTokenKind == null) return
            totalPenalty += bestTokenPenalty
            if (bestTokenSourcePenalty > maxSourcePenalty) {
                maxSourcePenalty = bestTokenSourcePenalty
            }
            if (bestTokenKind == MatchKind.FUZZY || worstTokenKind == MatchKind.FUZZY) {
                worstTokenKind = MatchKind.FUZZY
            } else if (bestTokenKind == MatchKind.SUBSTRING) {
                worstTokenKind = MatchKind.SUBSTRING
            }
        }

        val avgPenalty = totalPenalty / queryTokens.size
        val score = (SCORE_MULTI_WORD_MATCH - avgPenalty - maxSourcePenalty).coerceAtLeast(SCORE_FUZZY)
        onMatch(score, worstTokenKind)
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
                    val gap = bestSubsequenceGap(q, t)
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
     * Returns the tightest skipped-character gap across all possible starting matches of [query] in [target],
     * or null if [query] is not an ordered subsequence of [target].
     */
    private fun bestSubsequenceGap(query: String, target: String): Int? {
        var bestGap: Int? = null
        val firstChar = query[0]
        for (startIdx in 0..target.length - query.length) {
            if (target[startIdx] != firstChar) continue
            var qi = 1
            if (qi == query.length) return 0
            var ti = startIdx + 1
            while (ti < target.length && qi < query.length) {
                if (target[ti] == query[qi]) {
                    qi++
                    if (qi == query.length) {
                        val gap = (ti - startIdx + 1) - query.length
                        if (bestGap == null || gap < bestGap) {
                            bestGap = gap
                        }
                        if (gap == 0) return 0
                        break
                    }
                }
                ti++
            }
        }
        return bestGap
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
