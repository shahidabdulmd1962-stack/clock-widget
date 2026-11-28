package com.example.clockwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min

class ClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
        scheduleMidnightRefresh(context)
    }

    // Runs every time the user resizes the widget
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle
    ) {
        render(context, manager, id)
    }

    override fun onEnabled(context: Context) {
        scheduleMidnightRefresh(context)
    }

    override fun onDisabled(context: Context) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.cancel(refreshIntent(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, ClockWidgetProvider::class.java)
                )
                ids.forEach { render(context, manager, it) }
                if (ids.isNotEmpty()) scheduleMidnightRefresh(context)
            }
        }
    }

    private fun render(context: Context, manager: AppWidgetManager, id: Int) {
        val s = sizeScale(context, manager.getAppWidgetOptions(id))
        val locale = Locale.getDefault()
        val views = RemoteViews(context.packageName, R.layout.widget_clock)

        // Sizes: everything scales with the widget size
        setSize(views, intArrayOf(R.id.clock_hour, R.id.clock_minute), TIME_SIZE * s)
        setSize(views, intArrayOf(R.id.date_day, R.id.date_num, R.id.date_month), DATE_SIZE * s)
        setSize(views, intArrayOf(R.id.alarm_day, R.id.alarm_hour, R.id.alarm_min), ALARM_SIZE * s)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setViewLayoutWidth(R.id.alarm_icon, ICON_SIZE * s, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(R.id.alarm_icon, ICON_SIZE * s, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutMargin(
                R.id.row_time, RemoteViews.MARGIN_BOTTOM, -20f * s, TypedValue.COMPLEX_UNIT_DIP
            )
        }

        // Date: saturday 28 november
        val now = Date()
        views.setTextViewText(R.id.date_day, fmt("EEEE", now, locale))
        views.setTextViewText(R.id.date_num, fmt("d", now, locale))
        views.setTextViewText(R.id.date_month, fmt("MMMM", now, locale))

        // Next alarm: sun 07 15 (row is hidden when no alarm is set)
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val next = alarms.nextAlarmClock
        if (next == null) {
            views.setViewVisibility(R.id.row_alarm, View.GONE)
        } else {
            val at = Date(next.triggerTime)
            val hourPattern = if (DateFormat.is24HourFormat(context)) "HH" else "hh"
            views.setViewVisibility(R.id.row_alarm, View.VISIBLE)
            views.setTextViewText(R.id.alarm_day, fmt("EEE", at, locale))
            views.setTextViewText(R.id.alarm_hour, fmt(hourPattern, at, locale))
            views.setTextViewText(R.id.alarm_min, fmt("mm", at, locale))
            views.setOnClickPendingIntent(R.id.row_alarm, next.showIntent ?: clockIntent(context))
        }

        // Taps
        views.setOnClickPendingIntent(R.id.row_time, clockIntent(context))
        views.setOnClickPendingIntent(R.id.row_date, calendarIntent(context))

        manager.updateAppWidget(id, views)
    }

    private fun setSize(views: RemoteViews, ids: IntArray, dp: Float) {
        ids.forEach { views.setTextViewTextSize(it, TypedValue.COMPLEX_UNIT_DIP, dp) }
    }

    private fun fmt(pattern: String, date: Date, locale: Locale): String =
        SimpleDateFormat(pattern, locale).format(date).lowercase(locale)

    // How much bigger/smaller than the design size the widget currently is
    private fun sizeScale(context: Context, options: Bundle): Float {
        val landscape =
            context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val widthDp = options.getInt(
            if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
            else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
        )
        val heightDp = options.getInt(
            if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
            else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
        )
        val byWidth = if (widthDp > 0) widthDp / DESIGN_WIDTH else 1f
        val byHeight = if (heightDp > 0) heightDp / DESIGN_HEIGHT else 1f
        return min(byWidth, byHeight).coerceIn(0.35f, 2.5f)
    }

    private fun clockIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 1,
            Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun calendarIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 2,
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun refreshIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ClockWidgetProvider::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    // Refresh the date shortly after midnight
    private fun scheduleMidnightRefresh(context: Context) {
        val trigger = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, refreshIntent(context))
    }

    companion object {
        private const val ACTION_REFRESH = "com.example.clockwidget.ACTION_REFRESH"

        // Base sizes in dp, tuned for a widget of about 380 x 180 dp.
        // Change these to tweak the look.
        private const val DESIGN_WIDTH = 380f
        private const val DESIGN_HEIGHT = 180f
        private const val TIME_SIZE = 106f
        private const val DATE_SIZE = 30f
        private const val ALARM_SIZE = 28f
        private const val ICON_SIZE = 26f
    }
}
