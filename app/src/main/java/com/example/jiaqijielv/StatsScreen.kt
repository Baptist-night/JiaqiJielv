package com.example.jiaqijielv

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun StatsScreen(tasks: List<Task>, logs: List<LogEntry>, date: LocalDate, store: Store) {
    val week = (0..6).map { date.with(java.time.DayOfWeek.MONDAY).plusDays(it.toLong()) }
    val tasksByDate = week.associateWith { day -> store.tasksFor(day).filter { it.enabled } }
    val weekLogs = logs.filter { l ->
        l.done && week.any { day ->
            day.toString() == l.date && tasksByDate[day].orEmpty().any { it.id == l.taskId }
        }
    }
    val done = weekLogs.size
    val totalMinutes = weekLogs.sumOf { it.actualMinutes }
    fun minutesForKind(kind: String) = weekLogs.sumOf { l ->
        val day = LocalDate.parse(l.date)
        if (tasksByDate[day].orEmpty().any { it.id == l.taskId && it.kind == kind }) l.actualMinutes else 0
    }
    val study = minutesForKind("学习")
    val exercise = minutesForKind("运动")
    val today = LocalDate.now()
    fun doneCount(day: LocalDate): Int {
        val ids = store.tasksFor(day).filter { it.enabled }.map { it.id }.toSet()
        return logs.count { it.date == day.toString() && it.done && it.taskId in ids }
    }
    fun enabledCount(day: LocalDate) = store.tasksFor(day).count { it.enabled }
    var streak = 0
    var cursor = if (doneCount(today) > 0) today else today.minusDays(1)
    while (streak < 365 && doneCount(cursor) > 0) { streak++; cursor = cursor.minusDays(1) }
    val last4Weeks = (3 downTo 0).map { w ->
        val monday = today.with(java.time.DayOfWeek.MONDAY).minusWeeks(w.toLong())
        val days = (0..6).map { monday.plusDays(it.toLong()) }.filter { !it.isAfter(today) }
        val d = days.sumOf { doneCount(it) }
        val t = days.sumOf { enabledCount(it) }
        Triple(monday, d, t)
    }
    val planFrom = runCatching { LocalDate.parse(store.from()) }.getOrElse { today }
    val monthDays = (1..today.lengthOfMonth()).map { today.withDayOfMonth(it) }.filter { !it.isAfter(today) && !it.isBefore(planFrom) }
    val monthDone = monthDays.sumOf { doneCount(it) }
    val monthTotal = monthDays.sumOf { enabledCount(it) }
    val monthMinutes = logs.filter { l ->
        l.done && runCatching { LocalDate.parse(l.date) }.getOrNull()?.let {
            it.year == today.year && it.month == today.month && !it.isAfter(today)
        } == true
    }.sumOf { it.actualMinutes }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.ui_090), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(stringResource(R.string.ui_123), "$done 项", Modifier.weight(1f))
            MetricCard(stringResource(R.string.ui_124), "${totalMinutes/60}小时${totalMinutes%60}分", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(stringResource(R.string.ui_125), "${study/60}小时${study%60}分", Modifier.weight(1f))
            MetricCard(stringResource(R.string.ui_126), "${exercise}分钟", Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.ui_091), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        week.forEach { d ->
            val enabledIds = tasksByDate[d].orEmpty().map { it.id }.toSet()
            val count = logs.count { it.date == d.toString() && it.done && it.taskId in enabledIds }
            val max = enabledIds.size.coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${d.monthValue}/${d.dayOfMonth}", modifier = Modifier.width(55.dp), color = muted)
                LinearProgressIndicator(progress = { (count.toFloat()/max).coerceIn(0f,1f) },
                    modifier = Modifier.weight(1f).height(8.dp).clip(CircleShape))
                Text("$count/$max", modifier = Modifier.width(48.dp), color = muted)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.ui_092), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(stringResource(R.string.ui_127), "$streak 天", Modifier.weight(1f))
            MetricCard(stringResource(R.string.ui_128), "${if (monthTotal == 0) 0 else monthDone * 100 / monthTotal}%", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(stringResource(R.string.ui_129), "$monthDone 项", Modifier.weight(1f))
            MetricCard(stringResource(R.string.ui_130), "${monthMinutes / 60}小时${monthMinutes % 60}分", Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.ui_093), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom) {
            last4Weeks.forEach { (monday, d, t) ->
                val rate = if (t == 0) 0f else d.toFloat() / t
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom) {
                    Text("${(rate * 100).toInt()}%", color = muted, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height((70 * rate).dp.coerceAtLeast(3.dp))
                        .clip(RoundedCornerShape(6.dp)).background(Color(0xFF627FE0)))
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.ui_099, monday.monthValue, monday.dayOfMonth), color = muted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.ui_094), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        val catStats = Logic.categoryStats(tasksByDate, logs)
        if (catStats.isEmpty()) {
            Text(stringResource(R.string.ui_095), color = muted, fontSize = 12.sp)
        } else {
            catStats.forEach { cs ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(cs.category, modifier = Modifier.width(64.dp), fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(
                        progress = { if (cs.total == 0) 0f else (cs.done.toFloat() / cs.total).coerceIn(0f, 1f) },
                        modifier = Modifier.weight(1f).height(8.dp).clip(CircleShape))
                    Text(stringResource(R.string.ui_100, cs.done, cs.total, cs.minutes), modifier = Modifier.width(110.dp),
                        color = muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.ui_096), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(stringResource(R.string.ui_097), color = muted, fontSize = 12.sp)
        val ctx = LocalContext.current
        var usage by remember { mutableStateOf(getUsage(ctx)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text(stringResource(R.string.ui_017)) }
            Button(onClick = { usage = getUsage(ctx) }) { Text(stringResource(R.string.ui_018)) }
        }
        LaunchedEffect(Unit) { usage = getUsage(ctx) }
        if (usage.isNotEmpty()) {
            usage.take(8).forEach { (app, mins) ->
                Text(stringResource(R.string.ui_101, app, mins), color = muted, modifier = Modifier.padding(vertical = 2.dp))
            }
        } else {
            Text(stringResource(R.string.ui_098), color = muted, fontSize = 12.sp)
        }
    }
}

fun getUsage(context: Context): List<Pair<String, Long>> {
    return try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), context.packageName)
        if (mode != AppOpsManager.MODE_ALLOWED) return emptyList()
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val start = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant().toEpochMilli()
        // Primary: foreground time from usage events (more accurate than daily buckets).
        val totals = mutableMapOf<String, Long>()
        val foregroundSince = mutableMapOf<String, Long>()
        val events = manager.queryEvents(start, end)
        val event = android.app.usage.UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED,
                android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND ->
                    foregroundSince[event.packageName] = event.timeStamp
                android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED,
                android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val since = foregroundSince.remove(event.packageName)
                    if (since != null && event.timeStamp > since) {
                        totals[event.packageName] = (totals[event.packageName] ?: 0L) +
                            (event.timeStamp - since)
                    }
                }
            }
        }
        foregroundSince.forEach { (pkg, since) ->
            if (end > since) totals[pkg] = (totals[pkg] ?: 0L) + (end - since)
        }
        var result = totals.map { (pkg, ms) -> pkg to ms / 60000 }
            .filter { it.second > 0 }
        if (result.isEmpty()) {
            // Fallback: daily usage-stats buckets for today.
            result = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
                .groupBy { it.packageName }
                .map { (pkg, list) -> pkg to list.sumOf { it.totalTimeInForeground } / 60000 }
                .filter { it.second > 0 }
        }
        result.sortedByDescending { it.second }.take(12).map { (pkg, mins) ->
            val label = try {
                val ai = context.packageManager.getApplicationInfo(pkg, 0)
                context.packageManager.getApplicationLabel(ai).toString()
            } catch (_: Exception) { pkg }
            label to mins
        }
    } catch (_: Exception) { emptyList() }
}
