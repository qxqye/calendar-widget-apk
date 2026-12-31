package com.qxqye.calendarwidget

/** 4×2 官方档位：纯 TextView 布局 + resizeMode=none */
class CalendarWidget4x2Provider : SafeCalendarWidgetProvider() {
    override val layoutRes: Int = R.layout.widget_calendar_4x2
    override val maxRows: Int = 4
}
