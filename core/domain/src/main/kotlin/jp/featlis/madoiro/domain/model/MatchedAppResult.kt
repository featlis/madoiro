package jp.featlis.madoiro.domain.model

enum class MatchKind {
    EXACT,
    PREFIX,
    WORD_START,
    SUBSTRING,
    SUBSEQUENCE,
    FUZZY,
}

data class MatchedAppResult(
    val app: AppEntry,
    val score: Int,
    val matchKind: MatchKind,
)
