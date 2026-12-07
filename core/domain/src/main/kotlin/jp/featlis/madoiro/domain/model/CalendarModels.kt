package jp.featlis.madoiro.domain.model

data class CalendarEventItem(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean,
    val location: String? = null,
) {
    init {
        require(endMillis >= startMillis) { "endMillis ($endMillis) must be >= startMillis ($startMillis)" }
    }
}

sealed interface CalendarReadResult {
    data object PermissionDenied : CalendarReadResult
    data class Error(val reason: String) : CalendarReadResult
    data class Events(
        val todayEvents: List<CalendarEventItem>,
        val tomorrowEvents: List<CalendarEventItem>,
    ) : CalendarReadResult
}
