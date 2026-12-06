package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.DirectionDecision
import jp.featlis.madoiro.domain.model.DirectionDecisionSource
import jp.featlis.madoiro.domain.model.TrainDirection
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object TrainDirectionResolver {
    const val BEPPU_LAT = 33.2795
    const val BEPPU_LON = 131.5008
    const val TAKAJO_LAT = 33.2414
    const val TAKAJO_LON = 131.6552
    const val NEAR_RADIUS_KM = 4.5

    /** 04:30 in minutes from midnight. */
    const val MORNING_START_MINUTE = 270

    /** 16:30 in minutes from midnight. */
    const val EVENING_SWITCH_MINUTE = 990

    private const val EARTH_RADIUS_KM = 6371.0

    fun distanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2.0)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    fun resolve(
        minuteOfDay: Int,
        manualDirection: TrainDirection? = null,
        currentLat: Double? = null,
        currentLon: Double? = null,
    ): DirectionDecision {
        if (manualDirection != null) {
            return DirectionDecision(
                direction = manualDirection,
                source = DirectionDecisionSource.MANUAL,
            )
        }

        if (currentLat != null && currentLon != null) {
            val distTakajo = distanceKm(currentLat, currentLon, TAKAJO_LAT, TAKAJO_LON)
            val distBeppu = distanceKm(currentLat, currentLon, BEPPU_LAT, BEPPU_LON)

            if (distTakajo <= NEAR_RADIUS_KM && distTakajo < distBeppu) {
                return DirectionDecision(
                    direction = TrainDirection.TAKAJO_TO_BEPPU,
                    source = DirectionDecisionSource.LOCATION_NEAR_TAKAJO,
                )
            }
            if (distBeppu <= NEAR_RADIUS_KM && distBeppu < distTakajo) {
                return DirectionDecision(
                    direction = TrainDirection.BEPPU_TO_TAKAJO,
                    source = DirectionDecisionSource.LOCATION_NEAR_BEPPU,
                )
            }
        }

        val timeDirection = if (minuteOfDay in MORNING_START_MINUTE until EVENING_SWITCH_MINUTE) {
            TrainDirection.BEPPU_TO_TAKAJO
        } else {
            TrainDirection.TAKAJO_TO_BEPPU
        }
        return DirectionDecision(
            direction = timeDirection,
            source = DirectionDecisionSource.TIME_FALLBACK,
        )
    }
}
