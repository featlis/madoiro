package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.CalendarEventItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Splits calendar instances into today's and tomorrow's lists while respecting UTC-midnight
 * semantics for Android all-day events so yesterday's events never leak into today.
 */
object CalendarEventBucketer {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun bucketEvents(
        events: List<CalendarEventItem>,
        today: LocalDate,
        zoneId: ZoneId,
    ): Pair<List<CalendarEventItem>, List<CalendarEventItem>> {
        val tomorrow = today.plusDays(1)
        val todayStartMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val tomorrowStartMillis = tomorrow.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dayAfterTomorrowStartMillis = today.plusDays(2).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val todayBucket = ArrayList<CalendarEventItem>()
        val tomorrowBucket = ArrayList<CalendarEventItem>()

        val deduped = events.distinctBy { Triple(it.id, it.isAllDay, it.startMillis) }
        for (event in deduped) {
            if (event.isAllDay) {
                val startDate = Instant.ofEpochMilli(event.startMillis)
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                val rawEndDate = Instant.ofEpochMilli(event.endMillis)
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                val adjustedEndDate = if (
                    event.endMillis > event.startMillis &&
                    event.endMillis % MILLIS_PER_DAY != 0L
                ) {
                    rawEndDate.plusDays(1)
                } else {
                    rawEndDate
                }
                val endDateExclusive = if (adjustedEndDate.isAfter(startDate)) {
                    adjustedEndDate
                } else {
                    startDate.plusDays(1)
                }

                if (!today.isBefore(startDate) && today.isBefore(endDateExclusive)) {
                    todayBucket.add(event)
                }
                if (!tomorrow.isBefore(startDate) && tomorrow.isBefore(endDateExclusive)) {
                    tomorrowBucket.add(event)
                }
            } else {
                val inToday = if (event.startMillis == event.endMillis) {
                    event.startMillis in todayStartMillis until tomorrowStartMillis
                } else {
                    event.startMillis < tomorrowStartMillis && event.endMillis > todayStartMillis
                }
                if (inToday) {
                    todayBucket.add(event)
                }

                // Tomorrow bucket strictly includes events starting on tomorrow (cross-midnight stays in today only).
                val inTomorrow = event.startMillis >= tomorrowStartMillis &&
                    event.startMillis < dayAfterTomorrowStartMillis
                if (inTomorrow) {
                    tomorrowBucket.add(event)
                }
            }
        }

        val comparator = Comparator<CalendarEventItem> { a, b ->
            when {
                a.isAllDay != b.isAllDay -> if (a.isAllDay) -1 else 1
                a.isAllDay -> {
                    val titleCmp = a.title.compareTo(b.title)
                    if (titleCmp != 0) titleCmp else a.id.compareTo(b.id)
                }
                else -> {
                    val startCmp = a.startMillis.compareTo(b.startMillis)
                    if (startCmp != 0) startCmp else a.id.compareTo(b.id)
                }
            }
        }

        todayBucket.sortWith(comparator)
        tomorrowBucket.sortWith(comparator)
        return todayBucket to tomorrowBucket
    }
}
