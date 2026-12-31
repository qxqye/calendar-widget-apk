package com.qxqye.calendarwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

/** 诊断：2×4（与已知正常组件同规格）只加载 4x2 布局，不执行任何 RemoteViews 动作 */
class DiagLayoutOnlyProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            manager.updateAppWidget(id, RemoteViews(context.packageName, R.layout.widget_calendar_4x2))
        }
    }
}
