package jp.featlis.madoiro.domain.model

enum class NextStepKind {
    TRAIN_DIRECT,
    TRAIN_OITA_TRANSFER,
    CALENDAR_IN_PROGRESS,
    CALENDAR_UPCOMING,
    CALENDAR_TOMORROW,
    CALM_IDLE,
}

data class NextStepInfo(
    val kind: NextStepKind,
    val headline: String,
    val compactHeadline: String,
    val sunDotFraction: Float,
    val minutesUntil: Int?,
    val hasOitaTransferTag: Boolean = false,
)
