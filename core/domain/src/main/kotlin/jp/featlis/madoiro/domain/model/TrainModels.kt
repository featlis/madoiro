package jp.featlis.madoiro.domain.model

enum class TrainDirection {
    BEPPU_TO_TAKAJO,
    TAKAJO_TO_BEPPU,
}

enum class TrainDayType {
    WEEKDAY,
    HOLIDAY,
}

enum class TrainOrigin {
    PRESET,
    USER_ADDED,
}

data class TrainSchedule(
    val id: Long = 0L,
    val direction: TrainDirection,
    val dayType: TrainDayType,
    val departureMinutes: Int,
    val arrivalMinutes: Int?,
    val destination: String,
    val trainType: String = "普通",
    val requiresTransferAtOita: Boolean = false,
    val transferNote: String? = null,
    val origin: TrainOrigin = TrainOrigin.PRESET,
    val presetKey: String? = null,
    val isUserModified: Boolean = false,
    val isDeleted: Boolean = false,
)

data class TrainMetadata(
    val route: String,
    val source: String,
    val fetchedAt: String,
    val notes: String,
)

enum class DirectionDecisionSource {
    MANUAL,
    LOCATION_NEAR_TAKAJO,
    LOCATION_NEAR_BEPPU,
    TIME_FALLBACK,
}

data class DirectionDecision(
    val direction: TrainDirection,
    val source: DirectionDecisionSource,
)

object TrainTimeFormatter {
    fun formatMinutes(minutes: Int): String {
        val safe = ((minutes % 1440) + 1440) % 1440
        val hour = safe / 60
        val minute = safe % 60
        return "%02d:%02d".format(java.util.Locale.US, hour, minute)
    }

    fun parseHhMm(hhmm: String): Int {
        val parts = hhmm.trim().split(":")
        require(parts.size == 2) { "Invalid HH:mm time: $hhmm" }
        val hour = parts[0].toInt()
        val minute = parts[1].toInt()
        require(hour in 0..23 && minute in 0..59) { "Time out of range: $hhmm" }
        return hour * 60 + minute
    }
}
