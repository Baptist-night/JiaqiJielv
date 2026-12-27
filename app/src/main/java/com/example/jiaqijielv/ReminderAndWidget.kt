package com.example.jiaqijielv

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    private const val CHANNEL = "task_reminders"

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarm.canScheduleExactAlarms()
    }
    fun schedule(context: Context, store: Store) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // Cancel previous alarms generated for the next 24 hours, then rebuild a rolling schedule.
        val prefs = context.getSharedPreferences("holiday_rhythm", Context.MODE_PRIVATE)
        val oldIds = prefs.getString("alarm_ids", "")!!.split(',').mapNotNull { it.toIntOrNull() }
        oldIds.forEach { id ->
            val pi = PendingIntent.getBroadcast(context, id, Intent(context, TaskAlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pi != null) alarm.cancel(pi)
        }
        if (!store.remindersEnabled()) { prefs.edit().putString("alarm_ids", "").apply(); return }
        val now = LocalDateTime.now()
        val ids = mutableListOf<Int>()
        for (offset in 0..7) {
            val date = LocalDate.now().plusDays(offset.toLong())
            store.tasksFor(date).filter { it.enabled }.forEach { task ->
                val time = runCatching { LocalTime.parse(task.start) }.getOrNull() ?: return@forEach
                val at = date.atTime(time)
                if (at.isAfter(now)) {
                    val id = (date.toString() + task.id).hashCode()
                    val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
                        putExtra("title", task.title)
                        putExtra("task_date", date.toString())
                    }
                    val pi = PendingIntent.getBroadcast(context, id, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    if (canScheduleExact(context)) {
                        alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                    } else {
                        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                    }
                    ids.add(id)
                }
            }
        }
        prefs.edit().putString("alarm_ids", ids.joinToString(",")).apply()
    }

    fun showNotification(context: Context, title: String, date: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "日程提醒", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("该开始：$title")
            .setContentText("$date 的日程提醒 · 点击打开假期节律")
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { manager.notify((title + date).hashCode(), notification) }
    }
}

class TaskAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.showNotification(context, intent.getStringExtra("title") ?: "日程任务",
            intent.getStringExtra("task_date") ?: LocalDate.now().toString())
        ReminderScheduler.schedule(context, Store(context))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                ReminderScheduler.schedule(context, Store(context))
                RhythmWidget.updateAll(context, Store(context))
            }
        }
    }
}

class RhythmWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, manager, ids, Store(context))
    }
    companion object {
        fun updateAll(context: Context, store: Store) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, RhythmWidget::class.java)
            update(context, manager, manager.getAppWidgetIds(component), store)
            RhythmWidgetCompact.updateAll(context, store)
        }
        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray, store: Store) {
            val date = LocalDate.now()
            val tasks = store.tasksFor(date).filter { it.enabled }.sortedBy { it.start }
            val logs = store.logs().filter { it.date == date.toString() }
            val done = tasks.count { task -> logs.any { it.taskId == task.id && it.done } }
            val doneIds = logs.filter { it.done }.map { it.taskId }.toSet()
            val next = tasks.firstOrNull { task ->
                val time = runCatching { LocalTime.parse(task.start) }.getOrNull()
                task.id !in doneIds && time != null && time.isAfter(LocalTime.now())
            }
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_rhythm)
                views.setTextViewText(R.id.widget_date, "${date.monthValue}月${date.dayOfMonth}日 · 今日计划")
                views.setTextViewText(R.id.widget_progress, "已完成 $done / ${tasks.size} 项")
                views.setTextViewText(R.id.widget_next, next?.let { "下一项 ${it.start}  ${it.title}" } ?: "今天没有待开始的任务")
                val open = PendingIntent.getActivity(context, 71, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}

/** Compact variant: progress count + next task only. */
class RhythmWidgetCompact : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, manager, ids, Store(context))
    }
    companion object {
        fun updateAll(context: Context, store: Store) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, RhythmWidgetCompact::class.java)
            update(context, manager, manager.getAppWidgetIds(component), store)
        }
        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray, store: Store) {
            val date = LocalDate.now()
            val tasks = store.tasksFor(date).filter { it.enabled }.sortedBy { it.start }
            val logs = store.logs().filter { it.date == date.toString() }
            val done = tasks.count { task -> logs.any { it.taskId == task.id && it.done } }
            val doneIds = logs.filter { it.done }.map { it.taskId }.toSet()
            val next = tasks.firstOrNull { task ->
                val time = runCatching { LocalTime.parse(task.start) }.getOrNull()
                task.id !in doneIds && time != null && time.isAfter(LocalTime.now())
            }
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_rhythm_compact)
                views.setTextViewText(R.id.widget_compact_progress, "$done/${tasks.size}")
                views.setTextViewText(R.id.widget_compact_next,
                    next?.let { "${it.start} ${it.title}" } ?: "今日已完成")
                val open = PendingIntent.getActivity(context, 72, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_compact_root, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
