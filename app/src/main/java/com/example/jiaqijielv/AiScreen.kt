package com.example.jiaqijielv

import android.app.Activity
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
fun AiScreen(tasks: List<Task>, logs: List<LogEntry>, date: LocalDate, planName: String, context: Context, store: Store) {
    val weekDates = (0..6).map { date.with(java.time.DayOfWeek.MONDAY).plusDays(it.toLong()).toString() }
    val todayLogs = logs.filter { it.date == date.toString() }
    val enabledTodayIds = tasks.filter { it.enabled }.map { it.id }.toSet()
    val weekLogs = logs.filter { l ->
        l.done && l.date in weekDates &&
            store.tasksFor(LocalDate.parse(l.date)).any { it.enabled && it.id == l.taskId }
    }
    val completed = todayLogs.count { it.done && it.taskId in enabledTodayIds }
    val studyMins = todayLogs.filter { it.done }.sumOf { l ->
        store.tasksFor(date).firstOrNull { it.id == l.taskId && it.kind == "学习" }?.let { l.actualMinutes } ?: 0
    }
    val exerciseMins = todayLogs.filter { it.done }.sumOf { l ->
        store.tasksFor(date).firstOrNull { it.id == l.taskId && it.kind == "运动" }?.let { l.actualMinutes } ?: 0
    }
    val dailyReport = buildString {
        appendLine("请根据以下假期日程数据，给我一段几十字的客观、友善短评，并给出3-5个关键词。不要编造数据。")
        appendLine("计划：$planName；日期：$date")
        appendLine("今日完成：$completed/${tasks.count { it.enabled }} 项；学习：$studyMins 分钟；运动：$exerciseMins 分钟。")
        appendLine("今日任务明细：")
        tasks.forEach { t ->
            val l = todayLogs.lastOrNull { it.taskId == t.id }
            appendLine("- ${t.title}：${if(l?.done == true) "已完成" else "未记录/未完成"}；实际${l?.actualMinutes ?: 0}分钟${if(l?.note.isNullOrBlank()) "" else "；备注${l?.note}"}")
        }
    }
    val weeklyReport = buildString {
        appendLine("请总结以下一周假期执行情况：先给几十字客观短评，再给3-5个关键词。只根据数据判断，不要把未记录视为确定未完成。")
        appendLine("计划：$planName；统计周：${weekDates.first()} 至 ${weekDates.last()}。")
        appendLine("本周打卡完成 ${weekLogs.count { it.done }} 项，记录实际时长 ${weekLogs.filter { it.done }.sumOf { it.actualMinutes }} 分钟。")
        appendLine("每日记录：")
        weekDates.forEach { day ->
            val dayLogs = weekLogs.filter { it.date == day }
            val dayTasks = store.tasksFor(LocalDate.parse(day))
            val dayStudy = dayLogs.filter { it.done }.sumOf { l -> dayTasks.firstOrNull { it.id == l.taskId && it.kind == "学习" }?.let { l.actualMinutes } ?: 0 }
            val dayExercise = dayLogs.filter { it.done }.sumOf { l -> dayTasks.firstOrNull { it.id == l.taskId && it.kind == "运动" }?.let { l.actualMinutes } ?: 0 }
            appendLine("- $day：完成${dayLogs.count { it.done }}项；学习${dayStudy}分钟；运动${dayExercise}分钟。")
        }
        appendLine("任务类别：${tasks.filter { it.enabled }.joinToString("、") { it.title }}。")
    }
    var weeklyMode by remember(date) { mutableStateOf(false) }
    var review by remember(date) { mutableStateOf(store.review(date)) }
    LaunchedEffect(date, weeklyMode) { review = store.review(date, weeklyMode) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.ui_102), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !weeklyMode, onClick = {
                if (weeklyMode) { store.saveReview(date, review, true); weeklyMode = false }
            }, label = { Text(stringResource(R.string.ui_019)) })
            FilterChip(selected = weeklyMode, onClick = {
                if (!weeklyMode) { store.saveReview(date, review, false); weeklyMode = true }
            }, label = { Text(stringResource(R.string.ui_020)) })
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.ui_103), color = muted)
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = cardColor)) {
            Column(Modifier.padding(16.dp)) {
                Text(if (weeklyMode) "本周数据摘要" else "今日数据摘要", fontWeight = FontWeight.Bold)
                Text(if (weeklyMode) "打卡 ${weekLogs.count { it.done }} 项 · 实际记录 ${weekLogs.filter { it.done }.sumOf { it.actualMinutes }} 分钟"
                    else "完成 $completed 项 · 学习 ${studyMins} 分钟 · 运动 ${exerciseMins} 分钟", color = muted)
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = cardColor)) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.ui_104), fontWeight = FontWeight.Bold)
                val thisWeekDates = (0..6).map { date.with(java.time.DayOfWeek.MONDAY).plusDays(it.toLong()) }
                val lastWeekDates = thisWeekDates.map { it.minusWeeks(1) }
                fun rateOf(days: List<LocalDate>): Int {
                    val upto = days.filter { !it.isAfter(LocalDate.now()) }
                    val total = upto.sumOf { d -> store.tasksFor(d).count { it.enabled } }
                    val doneCount = upto.sumOf { d ->
                        val ids = store.tasksFor(d).filter { it.enabled }.map { it.id }.toSet()
                        logs.count { it.date == d.toString() && it.done && it.taskId in ids }
                    }
                    return if (total == 0) 0 else doneCount * 100 / total
                }
                val doneDays = logs.filter { it.done }
                    .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.toSet()
                val missed = Logic.mostMissed(
                    thisWeekDates.associateWith { store.tasksFor(it) }, logs, LocalDate.now())
                Text(stringResource(R.string.ui_106, rateOf(thisWeekDates), rateOf(lastWeekDates)), color = muted)
                Text(stringResource(R.string.ui_107, Logic.bestStreak(doneDays, LocalDate.now()), Logic.streak(doneDays, LocalDate.now())), color = muted)
                Text(if (missed != null) "本周最常落下的是「$missed」，可以考虑调时间或降低难度。" else "本周没有落下的任务。", color = muted)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, if (weeklyMode) weeklyReport else dailyReport)
            }
            context.startActivity(Intent.createChooser(intent, "发送日程给 AI"))
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text(if (weeklyMode) "分享本周摘要给 AI" else "分享今日摘要给 AI")
        }
        OutlinedTextField(review, { review = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp),
            label = { Text(stringResource(R.string.ui_021)) }, placeholder = { Text(stringResource(R.string.ui_022)) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { store.saveReview(date, review, weeklyMode) }) { Text(stringResource(R.string.ui_023)) }
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.ui_105), fontSize = 11.sp, color = muted)
        }
    }
}
