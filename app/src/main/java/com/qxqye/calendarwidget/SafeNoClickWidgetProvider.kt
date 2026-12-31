package com.qxqye.calendarwidget

/** 完全不设置任何 PendingIntent 的对照版 */
class SafeNoClickWidgetProvider : SafeCalendarWidgetProvider() {
    override val enableClick: Boolean = false
}
