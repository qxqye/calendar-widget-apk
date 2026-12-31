package com.qxqye.calendarwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** 安全版：只用 setTextViewText；默认仅底部 tv_more 挂点击 */
open class SafeCalendarWidgetProvider : AppWidgetProvider() {

    protected open val enableClick: Boolean = true
    protected open val layoutRes: Int = R.layout.widget_calendar_safe
    protected open val maxRows: Int = 6

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val granted = hasCalendarPermission(context)
        val events = if (granted) runCatching { queryTodayEvents(context) }.getOrDefault(emptyList()) else emptyList()
        val dateText = runCatching { formatTodayHeader() }.getOrDefault("今日")

        for (id in ids) {
            val views = RemoteViews(context.packageName, layoutRes)
            views.setTextViewText(R.id.tv_date, dateText)
            views.setTextViewText(
                R.id.tv_count,
                when {
                    !granted -> "点此授权读取系统日历"
                    events.isEmpty() -> "今日无日程"
                    else -> "今日 ${events.size} 项日程"
                }
            )

            val rowIds = intArrayOf(
                R.id.tv_row_0, R.id.tv_row_1, R.id.tv_row_2,
                R.id.tv_row_3, R.id.tv_row_4, R.id.tv_row_5
            ).take(maxRows)
            for (i in rowIds.indices) {
                val text = if (granted && i < events.size) {
                    val e = events[i]
                    val cd = if (e.countdownText.isEmpty()) "" else " (${e.countdownText})"
                    "${e.timeText}$cd ${e.title}"
                } else {
                    ""
                }
                views.setTextViewText(rowIds[i], text)
                val colorRes = when (events[i].phase) {
                    EventPhase.ENDING -> R.color.widget_state_ending
                    EventPhase.UPCOMING -> R.color.widget_state_upcoming
                    EventPhase.ONGOING -> R.color.widget_state_ongoing
                    EventPhase.NORMAL -> 0
                }
                if (colorRes != 0) {
                    views.setTextColor(rowIds[i], context.getColor(colorRes))
                }
            }

            views.setTextViewText(
                R.id.tv_more,
                when {
                    !granted -> "去授权 ›"
                    events.isEmpty() -> "打开日历 ›"
                    events.size > rowIds.size -> "查看全部 ${events.size} 项 ›"
                    else -> "打开日历 ›"
                }
            )

            if (enableClick) {
                val action = if (granted) MainActivity.ACTION_VIEW_ALL else MainActivity.ACTION_PERMISSION
                val pi = PendingIntent.getActivity(
                    context, id,
                    Intent(context, MainActivity::class.java).apply { this.action = action },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.tv_more, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}
