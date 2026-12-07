package jp.featlis.madoiro.domain.home

import kotlin.math.floor

/**
 * Computes how many favorite app rows fit cleanly without scrolling or clipping
 * and derives the per-device registration limit (bounded between 8 and 20).
 */
object FavoritesCapacityCalculator {
    const val MIN_REGISTRATION_LIMIT = 8
    const val MAX_REGISTRATION_LIMIT = 20
    const val ROW_HEIGHT_DP = 56f
    const val ROW_SPACING_DP = 6f
    const val REORDER_HEADER_HEIGHT_DP = 56f

    fun computeVisibleCount(
        availableHeightDp: Float,
        fontScale: Float = 1f,
        isReorderMode: Boolean = false,
    ): Int {
        if (!availableHeightDp.isFinite() || availableHeightDp <= 0f) return 0
        val headerDeduction = if (isReorderMode) REORDER_HEADER_HEIGHT_DP + ROW_SPACING_DP else 0f
        val usableHeight = (availableHeightDp - headerDeduction).coerceAtLeast(0f)
        val clampedScale = if (fontScale.isFinite()) fontScale.coerceIn(0.85f, 1.5f) else 1f
        val effectiveRowHeight = maxOf(48f, ROW_HEIGHT_DP * clampedScale)
        if (usableHeight < effectiveRowHeight) return 0
        val pitch = effectiveRowHeight + ROW_SPACING_DP
        return floor(((usableHeight + ROW_SPACING_DP) / pitch).toDouble())
            .toInt()
            .coerceIn(0, MAX_REGISTRATION_LIMIT)
    }

    fun computeGridColumns(
        availableWidthDp: Float,
        isLandscapePane: Boolean = false,
    ): Int {
        if (!availableWidthDp.isFinite() || availableWidthDp <= 0f) return 4
        return if (!isLandscapePane && availableWidthDp >= 290f) 5 else 4
    }

    fun computeGridVisibleCount(
        availableHeightDp: Float,
        availableWidthDp: Float,
        tileSizeDp: Float = 56f,
        spacingDp: Float = 8f,
        isLandscapePane: Boolean = false,
    ): Int {
        if (!availableHeightDp.isFinite() || !availableWidthDp.isFinite() ||
            !tileSizeDp.isFinite() || !spacingDp.isFinite() ||
            availableHeightDp <= 0f || availableWidthDp <= 0f || tileSizeDp <= 0f
        ) {
            return 0
        }
        val safeSpacing = spacingDp.coerceAtLeast(0f)
        val pitchY = tileSizeDp + safeSpacing
        if (pitchY <= 0f || availableHeightDp < tileSizeDp) return 0
        val cols = computeGridColumns(availableWidthDp = availableWidthDp, isLandscapePane = isLandscapePane)
        val rows = floor(((availableHeightDp + safeSpacing) / pitchY).toDouble()).toInt().coerceAtLeast(0)
        return (cols * rows).coerceIn(0, MAX_REGISTRATION_LIMIT)
    }

    fun computeRegistrationLimit(
        portraitLongEdgeDp: Float,
        fontScale: Float = 1f,
    ): Int {
        if (!portraitLongEdgeDp.isFinite() || portraitLongEdgeDp <= 0f) return MIN_REGISTRATION_LIMIT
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
