package jp.featlis.madoiro.domain.home

import kotlin.math.floor

/**
 * Computes how many favorite app rows fit cleanly without scrolling or clipping
 * and derives the per-device registration limit (bounded between 8 and 20).
 */
object FavoritesCapacityCalculator {
    const val MIN_REGISTRATION_LIMIT = 8
    const val MAX_REGISTRATION_LIMIT = 20
    const val ROW_HEIGHT_DP = 52f
    const val ROW_SPACING_DP = 6f
    const val REORDER_HEADER_HEIGHT_DP = 56f

    fun computeVisibleCount(
        availableHeightDp: Float,
        fontScale: Float = 1f,
        isReorderMode: Boolean = false,
    ): Int {
        val headerDeduction = if (isReorderMode) REORDER_HEADER_HEIGHT_DP + ROW_SPACING_DP else 0f
        val usableHeight = (availableHeightDp - headerDeduction).coerceAtLeast(0f)
        if (usableHeight < ROW_HEIGHT_DP) return 0
        val clampedScale = fontScale.coerceIn(1f, 1.5f)
        val effectiveRowHeight = ROW_HEIGHT_DP * clampedScale
        val pitch = effectiveRowHeight + ROW_SPACING_DP
        return floor(((usableHeight + ROW_SPACING_DP) / pitch).toDouble())
            .toInt()
            .coerceAtLeast(0)
    }

    fun computeRegistrationLimit(
        portraitLongEdgeDp: Float,
        fontScale: Float = 1f,
    ): Int {
        val estimatedSlotDp = maxOf(
            portraitLongEdgeDp * 0.62f,
            portraitLongEdgeDp - 330f,
        ).coerceAtLeast(0f)
        val rows = computeVisibleCount(
            availableHeightDp = estimatedSlotDp,
            fontScale = fontScale,
            isReorderMode = false,
        )
        return rows.coerceIn(MIN_REGISTRATION_LIMIT, MAX_REGISTRATION_LIMIT)
    }
}
