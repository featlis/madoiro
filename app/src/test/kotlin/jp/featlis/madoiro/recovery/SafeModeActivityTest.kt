package jp.featlis.madoiro.recovery

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import jp.featlis.madoiro.MainActivity
import jp.featlis.madoiro.R
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.prefs.UserSettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File
import java.time.Duration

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

    @Test
    fun `confirming reset clears db datastore mirror cache and triggers delayed termination`() {
        val context = RuntimeEnvironment.getApplication()
        val initialDb = MadoiroDatabase.getInstance(context)
        val dbFile = context.getDatabasePath(MadoiroDatabase.DATABASE_NAME).apply {
            parentFile?.mkdirs()
            writeText("stale-db")
        }
        val mirrorPrefs = context.getSharedPreferences(UserSettingsStore.SYNC_MIRROR_PREFS_NAME, Context.MODE_PRIVATE)
        mirrorPrefs.edit().putString("scene_mode", "NIGHT").commit()
        val crashLogFile = File(context.filesDir, "last_crash.log").apply { writeText("crash") }
        val cacheSentinel = File(context.cacheDir, "stale_cache.bin").apply { writeText("dirty") }

        val controller = Robolectric.buildActivity(SafeModeActivity::class.java).setup()
        val activity = controller.get()
        var terminated = false
        activity.processTerminationDelayMs = 10L
        activity.processTerminator = { terminated = true }

        try {
            activity.findViewById<Button>(R.id.btn_reset_and_restart).performClick()
            val dialog = ShadowAlertDialog.getLatestAlertDialog()
            assertNotNull(dialog)
            dialog!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))

            assertFalse(dbFile.exists())
            assertFalse(cacheSentinel.exists())
            assertFalse(crashLogFile.exists())
            assertNull(CrashLoopGuard.readLastCrashLog(context))
            assertTrue(mirrorPrefs.all.isEmpty())
            assertTrue("Expected processTerminator to run after reset", terminated)

            val nextIntent = shadowOf(activity).nextStartedActivity
            assertNotNull(nextIntent)
            assertEquals(MainActivity::class.java.name, nextIntent.component?.className)
            assertTrue((nextIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
            assertTrue((nextIntent.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0)

            val freshDb = MadoiroDatabase.getInstance(context)
            assertNotSame("MadoiroDatabase singleton must be cleared on reset", initialDb, freshDb)
        } finally {
            MadoiroDatabase.closeAndClearInstance()
            runCatching { controller.destroy() }
        }
    }
}
