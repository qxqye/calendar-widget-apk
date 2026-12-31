package com.qxqye.calendarwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class CalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACTION_REFRESH,
            "miui.appwidget.action.APPWIDGET_UPDATE" -> updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.qxqye.calendarwidget.REFRESH"
        private const val MAX_ROWS = 6

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CalendarWidgetProvider::class.java))
            if (ids.isNotEmpty()) updateWidgets(context, manager, ids)
        }

        private fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val granted = hasCalendarPermission(context)
            val events = if (granted) queryTodayEvents(context) else emptyList()
            val dateText = formatTodayHeader()

            for (appWidgetId in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_calendar_2x4)
                views.setTextViewText(R.id.tv_date, dateText)
                views.removeAllViews(R.id.ll_events)

                val openAction = if (granted) MainActivity.ACTION_VIEW_ALL else MainActivity.ACTION_PERMISSION
                val clickIntent = Intent(context, MainActivity::class.java).apply { action = openAction }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                val clickPi = PendingIntent.getActivity(context, appWidgetId, clickIntent, flags)
                views.setOnClickPendingIntent(R.id.widget_root, clickPi)
                views.setOnClickPendingIntent(R.id.tv_more, clickPi)

                if (!granted) {
                    views.setTextViewText(R.id.tv_count, "点此授权读取系统日历")
                    views.setTextViewText(R.id.tv_more, "去授权 ›")
                    views.addView(R.id.ll_events, RemoteViews(context.packageName, R.layout.widget_calendar_empty))
                } else {
                    val count = events.size
                    views.setTextViewText(
                        R.id.tv_count,
                        if (count == 0) "今日无日程" else "今日 $count 项日程"
                    )
                    if (events.isEmpty()) {
                        views.addView(R.id.ll_events, RemoteViews(context.packageName, R.layout.widget_calendar_empty))
                        views.setTextViewText(R.id.tv_more, "打开日历 ›")
                    } else {
                        for (event in events.take(MAX_ROWS)) {
                            val row = RemoteViews(context.packageName, R.layout.widget_calendar_row)
                            row.setTextViewText(R.id.tv_time, event.timeText)
                            row.setTextViewText(R.id.tv_title, event.title)
                            row.setImageViewResource(R.id.v_color, event.barRes)
                            views.addView(R.id.ll_events, row)
                        }
                        views.setTextViewText(
                            R.id.tv_more,
                            if (count > MAX_ROWS) "查看全部 $count 项 ›" else "打开日历 ›"
                        )
                    }
                }
                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
