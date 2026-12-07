package jp.featlis.madoiro.domain.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesCapacityCalculatorTest {

    @Test
    fun `computeVisibleCount scales with available height and leaves zero when too small`() {
        assertEquals(0, FavoritesCapacityCalculator.computeVisibleCount(0f, 1f))
        assertEquals(0, FavoritesCapacityCalculator.computeVisibleCount(52f, 1f))
        assertEquals(1, FavoritesCapacityCalculator.computeVisibleCount(56f, 1f))
        assertEquals(4, FavoritesCapacityCalculator.computeVisibleCount(256f, 1f))
        assertEquals(7, FavoritesCapacityCalculator.computeVisibleCount(480f, 1f))
        assertEquals(8, FavoritesCapacityCalculator.computeVisibleCount(490f, 1f))
    }

    @Test
    fun `computeVisibleCount handles small fontScale and non-finite bounds safely`() {
        val smallFontCount = FavoritesCapacityCalculator.computeVisibleCount(270f, fontScale = 0.85f)
        assertTrue("Expected compact rows under 0.85x fontScale", smallFontCount >= 5)
        assertEquals(0, FavoritesCapacityCalculator.computeVisibleCount(Float.NaN, 1f))
        assertEquals(0, FavoritesCapacityCalculator.computeVisibleCount(Float.POSITIVE_INFINITY, 1f))
        assertEquals(FavoritesCapacityCalculator.MAX_REGISTRATION_LIMIT, FavoritesCapacityCalculator.computeVisibleCount(10_000f, 1f))
        assertEquals(FavoritesCapacityCalculator.MIN_REGISTRATION_LIMIT, FavoritesCapacityCalculator.computeRegistrationLimit(Float.NaN))
    }

    @Test
    fun `computeVisibleCount shrinks under large fontScale and reorder mode header`() {
        val normalCount = FavoritesCapacityCalculator.computeVisibleCount(300f, fontScale = 1.0f)
        val largeFontCount = FavoritesCapacityCalculator.computeVisibleCount(300f, fontScale = 1.5f)
        val reorderCount = FavoritesCapacityCalculator.computeVisibleCount(
            availableHeightDp = 300f,
            fontScale = 1.0f,
            isReorderMode = true,
        )

        assertTrue("Expected fewer rows at 1.5x font scale ($largeFontCount < $normalCount)", largeFontCount < normalCount)
        assertTrue("Expected reorder header to reserve one slot ($reorderCount < $normalCount)", reorderCount < normalCount)
    }

    @Test
    fun `computeRegistrationLimit stays within 8 to 20 across device sizes`() {
        val compact = FavoritesCapacityCalculator.computeRegistrationLimit(470f, fontScale = 1.0f)
        val standardPhone = FavoritesCapacityCalculator.computeRegistrationLimit(915f, fontScale = 1.0f)
        val largePhone = FavoritesCapacityCalculator.computeRegistrationLimit(1080f, fontScale = 1.0f)
        val largeTablet = FavoritesCapacityCalculator.computeRegistrationLimit(1600f, fontScale = 1.0f)

        assertEquals(FavoritesCapacityCalculator.MIN_REGISTRATION_LIMIT, compact)
        assertTrue("Expected > 8 on 915dp phone but got $standardPhone", standardPhone > 8)
        assertTrue("Expected largePhone >= standardPhone", largePhone >= standardPhone)
        assertEquals(FavoritesCapacityCalculator.MAX_REGISTRATION_LIMIT, largeTablet)
    }

    @Test
    fun `computeGridColumns and computeGridVisibleCount handle portrait landscape and invalid inputs`() {
        assertEquals(5, FavoritesCapacityCalculator.computeGridColumns(360f, isLandscapePane = false))
        assertEquals(5, FavoritesCapacityCalculator.computeGridColumns(300f, isLandscapePane = false))
        assertEquals(4, FavoritesCapacityCalculator.computeGridColumns(260f, isLandscapePane = false))
        assertEquals(4, FavoritesCapacityCalculator.computeGridColumns(360f, isLandscapePane = true))

        // Portrait 380w x 200h with 56dp tile + 8dp spacing -> 5 cols * 3 rows = 15
        assertEquals(15, FavoritesCapacityCalculator.computeGridVisibleCount(200f, 380f, isLandscapePane = false))
        // Landscape right pane 320w x 160h -> 4 cols * 2 rows = 8 (> 3)
        assertEquals(8, FavoritesCapacityCalculator.computeGridVisibleCount(160f, 320f, isLandscapePane = true))
        // Invalid / zero / tiny heights
        assertEquals(0, FavoritesCapacityCalculator.computeGridVisibleCount(40f, 360f))
        assertEquals(0, FavoritesCapacityCalculator.computeGridVisibleCount(Float.NaN, 360f))
        assertEquals(0, FavoritesCapacityCalculator.computeGridVisibleCount(200f, -10f))
    }
}
