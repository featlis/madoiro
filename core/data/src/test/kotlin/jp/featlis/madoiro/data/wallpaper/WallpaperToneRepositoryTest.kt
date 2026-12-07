package jp.featlis.madoiro.data.wallpaper

import jp.featlis.madoiro.domain.color.WallpaperBackdropSample
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WallpaperToneRepositoryTest {

    @Test
    fun `start emits initial sample immediately and stop cleans up safely`() {
        val context = RuntimeEnvironment.getApplication()
        val repo = WallpaperToneRepository(context)
        val emitted = mutableListOf<WallpaperBackdropSample>()

        repo.start { emitted += it }
        assertTrue("Expected immediate initial emission on start()", emitted.isNotEmpty())
        assertTrue(emitted.first().sampleBackgroundsArgb.isNotEmpty())

        repo.stop()
    }
}
