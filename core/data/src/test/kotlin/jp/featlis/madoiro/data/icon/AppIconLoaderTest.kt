package jp.featlis.madoiro.data.icon

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppIconLoaderTest {

    private open class QuadrantColorDrawable : Drawable() {
        private val paint = Paint()

        private fun buildQuadrantBitmap(width: Int, height: Int): android.graphics.Bitmap {
            val midX = width / 2
            val midY = height / 2
            val pixels = IntArray(width * height)
            val blueColor = Color.rgb(30, 120, 240)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    pixels[y * width + x] = when {
                        x < midX && y < midY -> Color.RED
                        x >= midX && y < midY -> Color.WHITE
                        x < midX && y >= midY -> Color.BLACK
                        else -> blueColor
                    }
                }
            }
            return android.graphics.Bitmap.createBitmap(
                pixels,
                width,
                height,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().coerceAtLeast(1)
            val h = bounds.height().coerceAtLeast(1)
            val src = buildQuadrantBitmap(w, h)
            canvas.drawBitmap(src, bounds.left.toFloat(), bounds.top.toFloat(), paint)
        }

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    @Test
    fun `monochrome fallback renders pure neutral grayscale keeping white pure white and black pure black`() {
        val bitmap = AppIconLoader.renderDrawableToBitmap(
            drawable = QuadrantColorDrawable(),
            sizePx = 64,
            isMonochrome = true,
            resolvedTintArgb = AppIconLoader.MONOCHROME_LIGHT_TINT_ARGB,
        )

        assertEquals(64, bitmap.width)
        assertEquals(64, bitmap.height)
        assertEquals(255, Color.alpha(bitmap.getPixel(16, 16)))
        assertEquals(255, Color.alpha(bitmap.getPixel(48, 16)))

        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val a = Color.alpha(pixel)
                if (a > 0) {
                    val r = Color.red(pixel)
                    val g = Color.green(pixel)
                    val b = Color.blue(pixel)
                    assertEquals("Pixel ($x,$y) red != green ($r vs $g)", r, g)
                    assertEquals("Pixel ($x,$y) green != blue ($g vs $b)", g, b)
                }
            }
        }

        val whitePixel = bitmap.getPixel(48, 16)
        assertEquals(255, Color.red(whitePixel))
        assertEquals(255, Color.green(whitePixel))
        assertEquals(255, Color.blue(whitePixel))

        val blackPixel = bitmap.getPixel(16, 48)
        assertEquals(0, Color.red(blackPixel))
        assertEquals(0, Color.green(blackPixel))
        assertEquals(0, Color.blue(blackPixel))

        val redGrayPixel = bitmap.getPixel(16, 16)
        val blueGrayPixel = bitmap.getPixel(48, 48)
        assertTrue(Color.red(blueGrayPixel) > Color.red(redGrayPixel))
    }

    @Test
    fun `icon loader clamps oversized sizePx to MAX_ICON_SIZE_PX 192 and invokes mutate`() {
        assertEquals(192, AppIconLoader.MAX_ICON_SIZE_PX)
        var mutateCalled = false
        val spyDrawable = object : QuadrantColorDrawable() {
            override fun mutate(): Drawable {
                mutateCalled = true
                return this
            }
        }
        val bitmap = AppIconLoader.renderDrawableToBitmap(
            drawable = spyDrawable,
            sizePx = 256,
            isMonochrome = false,
            resolvedTintArgb = 0,
        )
        assertTrue("Expected drawable.mutate() to be called", mutateCalled)
        assertEquals(192, bitmap.width)
        assertEquals(192, bitmap.height)
    }
}
