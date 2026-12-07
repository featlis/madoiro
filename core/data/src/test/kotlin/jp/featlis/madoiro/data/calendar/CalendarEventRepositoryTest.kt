package jp.featlis.madoiro.data.calendar

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import jp.featlis.madoiro.domain.model.CalendarReadResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarEventRepositoryTest {

    private class FakeCalendarProvider(
        private val queryHandler: (Array<out String>?) -> Cursor?,
    ) : ContentProvider() {
        override fun onCreate(): Boolean = true
        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = queryHandler(projection)

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }

    @Test
    fun `excludes canceled, invisible, and declined events while returning confirmed visible ones`() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)

        val zone = ZoneId.of("Asia/Tokyo")
        val today = LocalDate.of(2026, 12, 7)
        val begin1 = today.atTime(LocalTime.of(10, 0)).atZone(zone).toInstant().toEpochMilli()
        val end1 = today.atTime(LocalTime.of(11, 0)).atZone(zone).toInstant().toEpochMilli()

        val provider = FakeCalendarProvider { projection ->
            val cols = projection ?: arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.SELF_ATTENDEE_STATUS,
                CalendarContract.Instances.STATUS,
                CalendarContract.Instances.VISIBLE,
            )
            MatrixCursor(cols).apply {
                addRow(arrayOf<Any?>(1L, "有効な予定", begin1, end1, 0, "Room A", CalendarContract.Attendees.ATTENDEE_STATUS_ACCEPTED, CalendarContract.Events.STATUS_CONFIRMED, 1))
                addRow(arrayOf<Any?>(2L, "キャンセル予定", begin1, end1, 0, null, CalendarContract.Attendees.ATTENDEE_STATUS_ACCEPTED, CalendarContract.Events.STATUS_CANCELED, 1))
                addRow(arrayOf<Any?>(3L, "非表示カレンダー", begin1, end1, 0, null, CalendarContract.Attendees.ATTENDEE_STATUS_ACCEPTED, CalendarContract.Events.STATUS_CONFIRMED, 0))
                addRow(arrayOf<Any?>(4L, "辞退予定", begin1, end1, 0, null, CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED, CalendarContract.Events.STATUS_CONFIRMED, 1))
            }
        }
        ShadowContentResolver.registerProviderInternal(CalendarContract.AUTHORITY, provider)

        val repo = CalendarEventRepository(app)
        val res = repo.loadTodayAndTomorrowEvents(zoneId = zone, today = today)
        assertTrue(res is CalendarReadResult.Events)
        val events = res as CalendarReadResult.Events
        assertEquals(listOf("有効な予定"), events.todayEvents.map { it.title })
    }

    @Test
    fun `maps SecurityException to PermissionDenied and generic exceptions to Error`() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)
        val zone = ZoneId.of("Asia/Tokyo")
        val today = LocalDate.of(2026, 12, 7)

        ShadowContentResolver.registerProviderInternal(
            CalendarContract.AUTHORITY,
            FakeCalendarProvider { throw SecurityException("revoked") },
        )
        val repo = CalendarEventRepository(app)
        assertEquals(
            CalendarReadResult.PermissionDenied,
            repo.loadTodayAndTomorrowEvents(zoneId = zone, today = today),
        )

        ShadowContentResolver.registerProviderInternal(
            CalendarContract.AUTHORITY,
            FakeCalendarProvider { throw IllegalStateException("calendar provider crash") },
        )
        val errRes = repo.loadTodayAndTomorrowEvents(zoneId = zone, today = today)
        assertTrue(errRes is CalendarReadResult.Error)
        assertEquals("calendar provider crash", (errRes as CalendarReadResult.Error).reason)
    }
}
