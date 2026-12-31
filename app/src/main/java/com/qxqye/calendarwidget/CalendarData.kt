package com.qxqye.calendarwidget

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CalendarContract
import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 一条日程展示数据 */
data class EventItem(
    val title: String,
    val timeText: String,
    val barRes: Int
)

private val BAR_RES = intArrayOf(
    R.drawable.bar_blue,
    R.drawable.bar_green,
    R.drawable.bar_orange,
    R.drawable.bar_purple,
    R.drawable.bar_red,
    R.drawable.bar_teal
)

fun hasCalendarPermission(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

/** 查询当天的全部日程实例（Instances 会自动展开重复日程） */
fun queryTodayEvents(context: Context): List<EventItem> {
    if (!hasCalendarPermission(context)) return emptyList()

    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, 1)
    val end = cal.timeInMillis

    val uri = ContentUris.appendId(
        ContentUris.appendId(CalendarContract.Instances.CONTENT_URI.buildUpon(), start),
        end
    ).build()

    val projection = arrayOf(
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.CALENDAR_ID
    )
    val timeFormat = SimpleDateFormat("HH:mm", Locale.CHINA)
    val result = ArrayList<EventItem>()

    val cursor: Cursor? = try {
        context.contentResolver.query(
            uri,
            projection,
            null,
            null,
            "${CalendarContract.Instances.BEGIN} ASC"
        )
    } catch (e: SecurityException) {
        null
    } catch (e: Exception) {
        null
    }

    cursor?.use { c ->
        val titleIdx = c.getColumnIndex(CalendarContract.Instances.TITLE)
        val beginIdx = c.getColumnIndex(CalendarContract.Instances.BEGIN)
        val allDayIdx = c.getColumnIndex(CalendarContract.Instances.ALL_DAY)
        val calIdIdx = c.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)

        while (c.moveToNext() && result.size < 200) {
            val title = if (titleIdx >= 0) c.getString(titleIdx) else null
            val begin = if (beginIdx >= 0) c.getLong(beginIdx) else 0L
            val allDay = allDayIdx >= 0 && c.getInt(allDayIdx) != 0
            val calendarId = if (calIdIdx >= 0) c.getLong(calIdIdx) else 0L

            val timeText = if (allDay) "全天" else timeFormat.format(Date(begin))
            val bar = BAR_RES[(calendarId % BAR_RES.size).toInt()]
            result.add(EventItem(title?.takeIf { it.isNotBlank() } ?: "无标题日程", timeText, bar))
        }
    }
    return result
}

/** 形如「12月31日 周四」 */
fun formatTodayHeader(): String =
    SimpleDateFormat("M月d日 E", Locale.CHINA).format(Date(System.currentTimeMillis()))

/** 判断两个时间是否同一天，供刷新与展示逻辑使用 */
fun isSameDay(a: Long, b: Long): Boolean =
    DateUtils.isToday(a) && DateUtils.isToday(b)
