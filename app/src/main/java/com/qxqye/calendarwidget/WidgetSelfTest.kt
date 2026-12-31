package com.qxqye.calendarwidget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.LinearLayout
import android.widget.RemoteViews

/** 在本进程内模拟桌面宿主 inflate + apply RemoteViews，定位具体抛异常的布局或动作 */
object WidgetSelfTest {

    fun run(context: Context): String {
        val sb = StringBuilder()
        val clickPi = PendingIntent.getActivity(
            context, 999,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun check(name: String, build: () -> RemoteViews) {
            try {
                val rv = build()
                rv.apply(context, LinearLayout(context))
                sb.append("OK   $name\n")
            } catch (t: Throwable) {
                sb.append("FAIL $name -> ${t.javaClass.simpleName}: ${t.message}\n")
                t.stackTrace?.take(3)?.forEach { sb.append("     at ${it.className}.${it.methodName}:${it.lineNumber}\n") }
            }
        }

        check("极简布局 + setText") {
            RemoteViews(context.packageName, R.layout.widget_test_min).apply {
                setTextViewText(R.id.tv_test, "test")
            }
        }

        check("4x2布局 无动作") {
            RemoteViews(context.packageName, R.layout.widget_calendar_4x2)
        }

        check("4x2布局 + setText") {
            RemoteViews(context.packageName, R.layout.widget_calendar_4x2).apply {
                setTextViewText(R.id.tv_date, "12月31日 周四")
                setTextViewText(R.id.tv_count, "今日 3 项日程")
                for (id in intArrayOf(R.id.tv_row_0, R.id.tv_row_1, R.id.tv_row_2, R.id.tv_row_3)) {
                    setTextViewText(id, "14:00  产品评审会")
                }
                setTextViewText(R.id.tv_more, "打开日历 ›")
            }
        }

        check("4x2布局 + setText + 底部点击") {
            RemoteViews(context.packageName, R.layout.widget_calendar_4x2).apply {
                setTextViewText(R.id.tv_date, "12月31日 周四")
                setOnClickPendingIntent(R.id.tv_more, clickPi)
            }
        }

        check("4x2布局 + setText + 根点击") {
            RemoteViews(context.packageName, R.layout.widget_calendar_4x2).apply {
                setTextViewText(R.id.tv_date, "12月31日 周四")
                setOnClickPendingIntent(R.id.widget_root, clickPi)
            }
        }

        check("可疑属性集 无动作") {
            RemoteViews(context.packageName, R.layout.widget_diag_attrs)
        }

        check("可疑属性集 + 根点击") {
            RemoteViews(context.packageName, R.layout.widget_diag_attrs).apply {
                setOnClickPendingIntent(R.id.widget_root, clickPi)
            }
        }

        check("安全2x4布局 无动作") {
            RemoteViews(context.packageName, R.layout.widget_calendar_safe)
        }

        check("旧2x4布局 无动作") {
            RemoteViews(context.packageName, R.layout.widget_calendar_2x4)
        }

        check("旧2x4布局 全套动作") {
            RemoteViews(context.packageName, R.layout.widget_calendar_2x4).apply {
                setTextViewText(R.id.tv_date, "12月31日 周四")
                setViewVisibility(R.id.row_0, View.VISIBLE)
                setImageViewResource(R.id.v_color_0, R.drawable.bar_blue)
                setOnClickPendingIntent(R.id.widget_root, clickPi)
            }
        }

        return sb.toString()
    }
}
