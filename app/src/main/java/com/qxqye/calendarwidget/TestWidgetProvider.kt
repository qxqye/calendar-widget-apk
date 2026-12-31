package com.qxqye.calendarwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class TestWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        CalendarWidgetProvider.trace(context, "TEST 2x4 onUpdate ids=${appWidgetIds.joinToString()}")
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_test_min)
            views.setTextViewText(R.id.tv_test, "2×4 极简 OK")
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
