package com.qxqye.calendarwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

open class CalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        trace(context, "onReceive: ${intent.action}")
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACTION_REFRESH,
            "miui.appwidget.action.APPWIDGET_UPDATE" -> updateAllWidgets(context, this::class.java)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.qxqye.calendarwidget.REFRESH"
        private const val TAG = "CalendarWidget"
        private const val MAX_ROWS = 6

        private val ROW_IDS = intArrayOf(
            R.id.row_0, R.id.row_1, R.id.row_2, R.id.row_3, R.id.row_4, R.id.row_5
        )
        private val TIME_IDS = intArrayOf(
            R.id.tv_time_0, R.id.tv_time_1, R.id.tv_time_2, R.id.tv_time_3, R.id.tv_time_4, R.id.tv_time_5
        )
        private val COLOR_IDS = intArrayOf(
            R.id.v_color_0, R.id.v_color_1, R.id.v_color_2, R.id.v_color_3, R.id.v_color_4, R.id.v_color_5
        )
        private val TITLE_IDS = intArrayOf(
            R.id.tv_title_0, R.id.tv_title_1, R.id.tv_title_2, R.id.tv_title_3, R.id.tv_title_4, R.id.tv_title_5
        )

        fun updateAllWidgets(context: Context, provider: Class<*> = CalendarWidgetProvider::class.java) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            if (ids.isNotEmpty()) updateWidgets(context, manager, ids)
        }

        fun readLastError(context: Context): String {
            val file = File(context.filesDir, "widget_error.log")
            return if (file.exists()) file.readText().takeLast(1200) else ""
        }

        fun readTrace(context: Context): String {
            val file = File(context.filesDir, "widget_trace.log")
            return if (file.exists()) file.readText().takeLast(800) else ""
        }

        fun trace(context: Context, msg: String) {
            runCatching {
                val file = File(context.filesDir, "widget_trace.log")
                val line = "${System.currentTimeMillis() % 100000} $msg\n"
                val text = (if (file.exists()) file.readText() else "") + line
                file.writeText(text.takeLast(3000))
            }
        }

        private fun saveError(context: Context, t: Throwable) {
            val sw = StringWriter()
            t.printStackTrace(PrintWriter(sw))
            trace(context, "ERROR: ${t.javaClass.simpleName}: ${t.message}")
            runCatching {
                File(context.filesDir, "widget_error.log").writeText(sw.toString().takeLast(4000))
            }
        }

        private fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            trace(context, "updateWidgets start ids=${ids.joinToString()}")
            try {
                val granted = hasCalendarPermission(context)
                val events = if (granted) runCatching { queryTodayEvents(context) }.getOrDefault(emptyList()) else emptyList()
                val dateText = runCatching { formatTodayHeader() }.getOrDefault("今日")

                for (appWidgetId in ids) {
                    val views = RemoteViews(context.packageName, R.layout.widget_calendar_2x4)
                    views.setTextViewText(R.id.tv_date, dateText)
                    for (i in 0 until MAX_ROWS) {
                        views.setViewVisibility(ROW_IDS[i], View.GONE)
                    }

                    val openAction = if (granted) MainActivity.ACTION_VIEW_ALL else MainActivity.ACTION_PERMISSION
                    val clickIntent = Intent(context, MainActivity::class.java).apply { action = openAction }
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    val clickPi = PendingIntent.getActivity(context, appWidgetId, clickIntent, flags)
                    views.setOnClickPendingIntent(R.id.widget_root, clickPi)
                    views.setOnClickPendingIntent(R.id.tv_more, clickPi)

                    if (!granted) {
                        views.setTextViewText(R.id.tv_count, "点此授权读取系统日历")
                        views.setTextViewText(R.id.tv_empty, "点此打开授权页面")
                        views.setViewVisibility(R.id.tv_empty, View.VISIBLE)
                        views.setTextViewText(R.id.tv_more, "去授权 ›")
                    } else {
                        val count = events.size
                        views.setTextViewText(
                            R.id.tv_count,
                            if (count == 0) "今日无日程" else "今日 $count 项日程"
                        )
                        if (events.isEmpty()) {
                            views.setTextViewText(R.id.tv_empty, "今日暂无日程")
                            views.setViewVisibility(R.id.tv_empty, View.VISIBLE)
                            views.setTextViewText(R.id.tv_more, "打开日历 ›")
                        } else {
                            for ((i, event) in events.take(MAX_ROWS).withIndex()) {
                                views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
                                views.setTextViewText(TIME_IDS[i], event.timeText)
                                views.setTextViewText(TITLE_IDS[i], event.title)
                                views.setImageViewResource(COLOR_IDS[i], event.barRes)
                            }
                            views.setTextViewText(
                                R.id.tv_more,
                                if (count > MAX_ROWS) "查看全部 $count 项 ›" else "打开日历 ›"
                            )
                        }
                    }
                    manager.updateAppWidget(appWidgetId, views)
                }
                File(context.filesDir, "widget_error.log").delete()
                trace(context, "updateWidgets ok")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to update widget", t)
                saveError(context, t)
            }
        }
    }
}
