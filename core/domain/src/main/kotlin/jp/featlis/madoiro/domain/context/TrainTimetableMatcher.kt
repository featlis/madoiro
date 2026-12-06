package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.OitaTransferDisplayMode
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainSchedule

object TrainTimetableMatcher {
    const val DIRECT_GAP_THRESHOLD_MINUTES = 45

    fun mergeForSlot(
        allSchedules: List<TrainSchedule>,
        direction: TrainDirection,
        dayType: TrainDayType,
    ): List<TrainSchedule> {
        val activeInSlot = allSchedules.filter {
            it.direction == direction && it.dayType == dayType && !it.isDeleted
        }
        val userAddedMinutes = activeInSlot
            .asSequence()
            .filter { it.origin == TrainOrigin.USER_ADDED }
            .map { it.departureMinutes }
            .toHashSet()

        return activeInSlot
            .filter { schedule ->
                schedule.origin == TrainOrigin.USER_ADDED || schedule.departureMinutes !in userAddedMinutes
            }
            .sortedWith(
                compareBy<TrainSchedule>(
                    { it.departureMinutes },
                    { it.requiresTransferAtOita },
                    { it.id },
                ),
            )
    }

    fun upcomingTrains(
        allSchedules: List<TrainSchedule>,
        direction: TrainDirection,
        dayType: TrainDayType,
        nowMinuteOfDay: Int,
        directOnly: Boolean = false,
        limit: Int = 5,
    ): List<TrainSchedule> {
        return mergeForSlot(allSchedules, direction, dayType)
            .asSequence()
            .filter { it.departureMinutes >= nowMinuteOfDay }
            .filter { !directOnly || !it.requiresTransferAtOita }
            .take(limit)
            .toList()
    }

    fun pickHomeCandidate(
        upcoming: List<TrainSchedule>,
        nowMinuteOfDay: Int,
        transferMode: OitaTransferDisplayMode,
    ): TrainSchedule? {
        val candidates = upcoming
            .filter { it.departureMinutes >= nowMinuteOfDay && !it.isDeleted }
            .sortedBy { it.departureMinutes }
        if (candidates.isEmpty()) return null

        return when (transferMode) {
            OitaTransferDisplayMode.DETAIL_SHEET_ONLY -> {
                candidates.firstOrNull { !it.requiresTransferAtOita }
            }
            OitaTransferDisplayMode.ALWAYS_CHRONOLOGICAL -> {
                candidates.firstOrNull()
            }
            OitaTransferDisplayMode.DIRECT_GAP_ONLY -> {
                val firstDirect = candidates.firstOrNull { !it.requiresTransferAtOita }
                val firstTransfer = candidates.firstOrNull { it.requiresTransferAtOita }
                if (firstDirect == null) {
                    firstTransfer
                } else {
                    val minutesUntilDirect = firstDirect.departureMinutes - nowMinuteOfDay
                    if (
                        minutesUntilDirect > DIRECT_GAP_THRESHOLD_MINUTES &&
                        firstTransfer != null &&
                        firstTransfer.departureMinutes < firstDirect.departureMinutes
                    ) {
                        firstTransfer
                    } else {
                        firstDirect
                    }
                }
            }
        }
    }
}
