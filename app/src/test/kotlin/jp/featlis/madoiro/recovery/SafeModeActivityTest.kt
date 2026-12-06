package jp.featlis.madoiro.recovery

import android.app.AlertDialog
import android.widget.Button
import android.widget.TextView
import jp.featlis.madoiro.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafeModeActivityTest {

    @Test
    fun `renders title, three recovery buttons, and empty log fallback`() {
        val activity = Robolectric.buildActivity(SafeModeActivity::class.java).setup().get()

        val title = activity.findViewById<TextView>(R.id.safe_mode_title)
        val crashLog = activity.findViewById<TextView>(R.id.safe_mode_crash_log)
        val restoreButton = activity.findViewById<Button>(R.id.btn_restore_home)
        val resetButton = activity.findViewById<Button>(R.id.btn_reset_and_restart)
        val copyButton = activity.findViewById<Button>(R.id.btn_copy_crash_log)

        assertEquals("Madoiro セーフモード", title.text.toString())
        assertEquals("記録されたクラッシュログはありません", crashLog.text.toString())
        assertNotNull(restoreButton)
        assertNotNull(resetButton)
        assertNotNull(copyButton)
    }

    @Test
    fun `clicking reset button shows confirmation dialog with destructive scope`() {
        val activity = Robolectric.buildActivity(SafeModeActivity::class.java).setup().get()

        activity.findViewById<Button>(R.id.btn_reset_and_restart).performClick()

        val dialog: AlertDialog? = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(dialog)
        assertTrue(dialog!!.isShowing)
        val message = shadowOf(dialog).message?.toString().orEmpty()
        assertTrue(
            "Expected reset confirmation message but got: $message",
            message.contains(SafeModeActivity.RESET_CONFIRMATION_MESSAGE),
        )
    }
}
