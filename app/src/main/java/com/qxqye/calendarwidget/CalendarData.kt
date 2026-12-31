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

/** 跨天日程所处阶段 */
enum class EventPhase {
    NORMAL,     // 单日普通日程，沿用默认文字色
    UPCOMING,   // 即将开始（黄）
    ONGOING,    // 进行中（绿）
    ENDING      // 即将结束（红）
}

/** 即将开始 / 即将结束的时间窗口（小时） */
const val PHASE_WINDOW_HOURS = 24L

/** 一条日程展示数据 */
data class EventItem(
    val title: String,
    val timeText: String,
    val barRes: Int,
    val begin: Long = 0L,
    val phase: EventPhase = EventPhase.NORMAL,
    val countdownText: String = ""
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
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.CALENDAR_ID
    )
    val now = System.currentTimeMillis()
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
        val endIdx = c.getColumnIndex(CalendarContract.Instances.END)
        val allDayIdx = c.getColumnIndex(CalendarContract.Instances.ALL_DAY)
        val calIdIdx = c.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)

        while (c.moveToNext() && result.size < 200) {
            val title = if (titleIdx >= 0) c.getString(titleIdx) else null
            val begin = if (beginIdx >= 0) c.getLong(beginIdx) else 0L
            val end = if (endIdx >= 0) c.getLong(endIdx) else begin
            val allDay = allDayIdx >= 0 && c.getInt(allDayIdx) != 0
            val calendarId = if (calIdIdx >= 0) c.getLong(calIdIdx) else 0L

            val phase = classifyPhase(begin, end, now)
            result.add(
                EventItem(
                    title = title?.takeIf { it.isNotBlank() } ?: "无标题日程",
                    timeText = formatEventTime(begin, end, allDay),
                    barRes = BAR_RES[(calendarId % BAR_RES.size).toInt()],
                    begin = begin,
                    phase = phase,
                    countdownText = formatCountdown(begin, end, phase, now)
                )
            )
        }
    }
    // 即将结束 > 即将开始 > 进行中 > 普通日程，保证 4×2 只显示前 4 行时关键状态不被截掉
    val priority = mapOf(
        EventPhase.ENDING to 0,
        EventPhase.UPCOMING to 1,
        EventPhase.ONGOING to 2,
        EventPhase.NORMAL to 3
    )
    result.sortWith(compareBy<EventItem> { priority[it.phase] ?: 9 }.thenBy { it.begin })
    return result
}

/** 取本地 0 点，用于按天数判断跨天日程阶段 */
private fun dayStart(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** 起止时间：同日 HH:mm–HH:mm，跨日 M/d HH:mm–M/d HH:mm，全天标注截止日 */
private fun formatEventTime(begin: Long, end: Long, allDay: Boolean): String {
    val timeFmt = SimpleDateFormat("HH:mm", Locale.CHINA)
    val dateTimeFmt = SimpleDateFormat("M/d HH:mm", Locale.CHINA)
    if (allDay) {
        return if (end > begin && dayStart(end) > dayStart(begin))
            "全天至 ${SimpleDateFormat("M/d", Locale.CHINA).format(Date(end))}"
        else "全天"
    }
    if (end <= begin) return timeFmt.format(Date(begin))
    return if (dayStart(end) == dayStart(begin))
        "${timeFmt.format(Date(begin))}–${timeFmt.format(Date(end))}"
    else "${dateTimeFmt.format(Date(begin))}–${dateTimeFmt.format(Date(end))}"
}

/** 倒计时：即将开始「Xh后」，进行中/即将结束「剩Xh / 剩X天」 */
private fun formatCountdown(
    begin: Long, end: Long, phase: EventPhase, now: Long
): String {
    val delta = when (phase) {
        EventPhase.UPCOMING -> begin - now
        EventPhase.ENDING, EventPhase.ONGOING -> end - now
        EventPhase.NORMAL -> return ""
    }
    if (delta <= 0) return ""
    val mins = Math.max(1, delta / 60000L)
    val unit = when {
        mins < 60 -> "${mins}分"
        mins < 1440 -> "${mins / 60}h"
        else -> "${mins / 1440}天"
    }
    return if (phase == EventPhase.UPCOMING) "${unit}后" else "剩$unit"
}

/** 判断跨天订阅日程的当前阶段；单日日程保持默认色 */
fun classifyPhase(begin: Long, end: Long, now: Long = System.currentTimeMillis()): EventPhase {
    if (end <= begin) return EventPhase.NORMAL
    if (dayStart(end) <= dayStart(begin)) return EventPhase.NORMAL
    val windowMs = PHASE_WINDOW_HOURS * 3600000L
    return when {
        begin > now -> if (begin - now <= windowMs) EventPhase.UPCOMING else EventPhase.NORMAL
        end - now <= windowMs -> EventPhase.ENDING
        else -> EventPhase.ONGOING
    }
}

/** 形如「12月31日 周四」 */
fun formatTodayHeader(): String =
    SimpleDateFormat("M月d日 E", Locale.CHINA).format(Date(System.currentTimeMillis()))

/** 判断两个时间是否同一天，供刷新与展示逻辑使用 */
fun isSameDay(a: Long, b: Long): Boolean =
    DateUtils.isToday(a) && DateUtils.isToday(b)
