package jp.featlis.madoiro.domain.model

enum class NextStepKind {
    CALENDAR_IN_PROGRESS,
    CALENDAR_UPCOMING,
    CALENDAR_TOMORROW,
    CALENDAR_ALL_DAY,
    CALM_IDLE,
}

data class NextStepInfo(
    val kind: NextStepKind,
    val headline: String,
    val compactHeadline: String,
    val sunDotFraction: Float,
    val minutesUntil: Int?,
)
