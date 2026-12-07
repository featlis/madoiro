package jp.featlis.madoiro.data.calendar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import jp.featlis.madoiro.domain.context.CalendarEventBucketer
import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.CalendarReadResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarEventRepository(
    private val context: Context,
) {
    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadTodayAndTomorrowEvents(
        zoneId: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zoneId),
    ): CalendarReadResult = withContext(Dispatchers.IO) {
        if (!hasPermission()) {
            return@withContext CalendarReadResult.PermissionDenied
        }

        val todayStartMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val tomorrowEndMillis = today.plusDays(2).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        val utcTodayStartMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val utcTomorrowEndMillis = today.plusDays(2).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() - 1L

        val queryStartMillis = minOf(todayStartMillis, utcTodayStartMillis)
        val queryEndMillis = maxOf(tomorrowEndMillis, utcTomorrowEndMillis)

        val events = try {
            queryInstances(queryStartMillis, queryEndMillis)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            return@withContext CalendarReadResult.PermissionDenied
        } catch (error: Throwable) {
            return@withContext CalendarReadResult.Error(error.message ?: error.javaClass.simpleName)
        }

        val (todayList, tomorrowList) = CalendarEventBucketer.bucketEvents(
            events = events,
            today = today,
            zoneId = zoneId,
        )

        CalendarReadResult.Events(
            todayEvents = todayList,
            tomorrowEvents = tomorrowList,
        )
    }

    private fun queryInstances(
        rangeStartMillis: Long,
        rangeEndMillis: Long,
    ): List<CalendarEventItem> {
        val result = ArrayList<CalendarEventItem>()
        val cursor = CalendarContract.Instances.query(
            context.contentResolver,
            PROJECTION,
            rangeStartMillis,
            rangeEndMillis,
        ) ?: return emptyList()

        cursor.use { c ->
            val idxId = c.getColumnIndex(CalendarContract.Instances.EVENT_ID)
            val idxTitle = c.getColumnIndex(CalendarContract.Instances.TITLE)
            val idxBegin = c.getColumnIndex(CalendarContract.Instances.BEGIN)
            val idxEnd = c.getColumnIndex(CalendarContract.Instances.END)
            val idxAllDay = c.getColumnIndex(CalendarContract.Instances.ALL_DAY)
            val idxLocation = c.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
            val idxAttendeeStatus = c.getColumnIndex(CalendarContract.Instances.SELF_ATTENDEE_STATUS)
            val idxStatus = c.getColumnIndex(CalendarContract.Instances.STATUS)
            val idxVisible = c.getColumnIndex(CalendarContract.Instances.VISIBLE)

            while (c.moveToNext()) {
                val isAllDay = idxAllDay >= 0 && c.getInt(idxAllDay) == 1

                val status = if (idxStatus >= 0) c.getInt(idxStatus) else CalendarContract.Events.STATUS_CONFIRMED
                if (status == CalendarContract.Events.STATUS_CANCELED) continue

                val visible = if (idxVisible >= 0) c.getInt(idxVisible) else 1
                if (visible == 0) continue

                val attendeeStatus = if (idxAttendeeStatus >= 0) c.getInt(idxAttendeeStatus) else 0
                if (attendeeStatus == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue

                val id = if (idxId >= 0) c.getLong(idxId) else 0L
                val title = (if (idxTitle >= 0) c.getString(idxTitle) else null)
                    ?.takeIf { it.isNotBlank() } ?: "予定"
                val begin = if (idxBegin >= 0) c.getLong(idxBegin) else continue
                val end = if (idxEnd >= 0) c.getLong(idxEnd) else begin
                val location = if (idxLocation >= 0) c.getString(idxLocation)?.takeIf { it.isNotBlank() } else null

                result.add(
                    CalendarEventItem(
                        id = id,
                        title = title,
                        startMillis = begin,
                        endMillis = end,
                        isAllDay = isAllDay,
                        location = location,
                    ),
                )
            }
        }
        return result
    }

    companion object {
        private val PROJECTION = arrayOf(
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
    }
}
