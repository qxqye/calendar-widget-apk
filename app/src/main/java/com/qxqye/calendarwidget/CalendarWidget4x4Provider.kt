package com.qxqye.calendarwidget

import android.content.Context
import android.content.Intent

class CalendarWidget4x4Provider : CalendarWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        trace(context, "4x4 onReceive: ${intent.action}")
        super.onReceive(context, intent)
    }
}
