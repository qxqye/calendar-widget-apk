package com.qxqye.calendarwidget

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        const val ACTION_VIEW_ALL = "com.qxqye.calendarwidget.VIEW_ALL"
        const val ACTION_PERMISSION = "com.qxqye.calendarwidget.PERMISSION"
        private const val REQ_CALENDAR = 1001
    }

    private lateinit var statusView: TextView
    private lateinit var listView: TextView
    private lateinit var errorView: TextView
    private lateinit var diagView: TextView
    private val dark by lazy { resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.app_name)

        val padding = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }

        val titleView = TextView(this).apply {
            text = "日程小组件（2×4）"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (dark) Color.WHITE else Color.parseColor("#1F2329"))
        }
        root.addView(titleView)

        statusView = TextView(this).apply {
            textSize = 14f
            setTextColor(if (dark) Color.parseColor("#E8EAED") else Color.parseColor("#1F2329"))
            setPadding(0, (16 * resources.displayMetrics.density).toInt(), 0, (12 * resources.displayMetrics.density).toInt())
        }
        root.addView(statusView)

        val grantBtn = Button(this).apply {
            text = "授权读取系统日历"
            setOnClickListener {
                requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQ_CALENDAR)
            }
        }
        root.addView(grantBtn)

        val pinBtn = Button(this).apply {
            text = "添加 4×2 小组件到桌面"
            setOnClickListener { pinWidget() }
        }
        root.addView(pinBtn)

        val diagBtn = Button(this).apply {
            text = "运行渲染自检（定位报错）"
            setOnClickListener {
                runCatching {
                    java.io.File(filesDir, "widget_trace.log").delete()
                    java.io.File(filesDir, "widget_error.log").delete()
                }
                diagView.text = WidgetSelfTest.run(this@MainActivity)
            }
        }
        root.addView(diagBtn)

        listView = TextView(this).apply {
            textSize = 13f
            setTextColor(if (dark) Color.parseColor("#C8CCD2") else Color.parseColor("#44494F"))
            setPadding(0, (18 * resources.displayMetrics.density).toInt(), 0, 0)
        }
        root.addView(listView)

        diagView = TextView(this).apply {
            textSize = 11f
            setTextColor(if (dark) Color.parseColor("#9AA0A6") else Color.parseColor("#666B72"))
            setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
        }
        root.addView(diagView)

        errorView = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#E5484D"))
            setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
        }
        root.addView(errorView)

        val guide = TextView(this).apply {
            text = "添加方式：桌面双指捏合 → 小部件 → 搜索 →「安卓小部件」→ 选择「日程·4×2」\n" +
                "其余条目为兼容性对照，可忽略。\n" +
                "权限：仅读取系统日历日程，不上传任何数据。\n" +
                "刷新：系统定时刷新 + 打开本 App 后即时刷新。"
            textSize = 12f
            setTextColor(if (dark) Color.parseColor("#9AA0A6") else Color.parseColor("#8A9099"))
            setPadding(0, (20 * resources.displayMetrics.density).toInt(), 0, 0)
            gravity = Gravity.START
        }
        root.addView(guide)

        setContentView(ScrollView(this).apply {
            addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

        refreshContent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        refreshContent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshContent(intent)
    }

    private fun refreshContent(intent: Intent?) {
        val granted = hasCalendarPermission(this)
        statusView.text = if (granted) "日历权限：已授权" else "日历权限：未授权（小组件将显示授权引导）"
        val lastError = CalendarWidgetProvider.readLastError(this)
        val trace = CalendarWidgetProvider.readTrace(this)
        errorView.text = buildString {
            if (lastError.isNotEmpty()) append("异常日志：\n$lastError\n\n")
            if (trace.isNotEmpty()) append("广播记录：\n$trace")
        }
        if (!granted) {
            listView.text = ""
            return
        }
        val events = queryTodayEvents(this)
        val header = "今日共 ${events.size} 项日程\n" +
            (if (events.isEmpty()) "今日暂无日程" else events.take(100).joinToString("\n") { "${it.timeText}  ${it.title}" })
        listView.text = if (intent?.action == ACTION_VIEW_ALL) header else ""
    }

    private fun pinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (!manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(this, "请长按桌面 → 小部件 → 安卓小部件 手动添加", Toast.LENGTH_LONG).show()
            return
        }
        val provider = ComponentName(this, CalendarWidget4x2Provider::class.java)
        val ok = manager.requestPinAppWidget(provider, null, null)
        if (!ok) {
            Toast.makeText(this, "当前桌面未弹出添加确认，请从桌面小部件入口手动添加", Toast.LENGTH_LONG).show()
        }
    }

    private fun refreshAllWidgets(context: android.content.Context) {
        val manager = AppWidgetManager.getInstance(context)
        for (cls in arrayOf(
            CalendarWidget4x2Provider::class.java,
            SafeCalendarWidgetProvider::class.java,
            SafeNoClickWidgetProvider::class.java
        )) {
            val ids = manager.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(context, cls)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                )
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CALENDAR) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (granted) {
                refreshAllWidgets(this)
            }
            refreshContent(intent)
        }
    }
}
