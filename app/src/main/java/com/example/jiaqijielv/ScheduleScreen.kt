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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun ScheduleScreen(
    tasks: List<Task>, selected: LocalDate, weekOffset: Int,
    onDate: (LocalDate) -> Unit, onWeek: (Int) -> Unit, onEdit: (Task) -> Unit,
    daySummary: (LocalDate) -> Pair<Int, Int>,
    recordFor: (Task, LocalDate) -> LogEntry?,
    onMove: (Task, Int) -> Unit, onApplyRange: () -> Unit, onWeekTemplates: () -> Unit,
    onDefaultTemplate: () -> Unit
) {
    val monday = selected.with(java.time.DayOfWeek.MONDAY).plusWeeks(weekOffset.toLong())
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onWeek(-1) }) { Icon(Icons.Default.ChevronLeft, null) }
            Text(stringResource(R.string.ui_089, monday.monthValue, monday.dayOfMonth, monday.plusDays(6).monthValue, monday.plusDays(6).dayOfMonth),
                modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            IconButton(onClick = { onWeek(1) }) { Icon(Icons.Default.ChevronRight, null) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (0..6).forEach { i ->
                val d = monday.plusDays(i.toLong())
                val summary = daySummary(d)
                val sel = d == selected
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (sel) Color(0xFF627FE0) else cardColor)
                    .clickable { onDate(d) }.padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(listOf("一","二","三","四","五","六","日")[i], fontSize = 10.sp,
                        color = if (sel) Color.White.copy(alpha = 0.85f) else muted)
                    Text("${d.dayOfMonth}", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        color = if (sel) Color.White else ink)
                    Text("${summary.first}/${summary.second}", fontSize = 10.sp,
                        color = if (sel) Color.White.copy(alpha = 0.9f) else muted)
                    LinearProgressIndicator(
                        progress = { if (summary.second == 0) 0f else (summary.first.toFloat()/summary.second).coerceIn(0f,1f) },
                        modifier = Modifier.padding(top = 3.dp).fillMaxWidth().height(3.dp).clip(CircleShape),
                        color = if (sel) Color.White else Color(0xFF627FE0),
                        trackColor = if (sel) Color.White.copy(alpha = 0.35f) else Color(0xFF627FE0).copy(alpha = 0.18f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ui_087), fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onWeekTemplates) { Text(stringResource(R.string.ui_014)) }
            TextButton(onClick = onDefaultTemplate) { Text(stringResource(R.string.ui_015)) }
            TextButton(onClick = onApplyRange) { Text(stringResource(R.string.ui_016)) }
        }
        val visibleTasks = tasks.filter { it.enabled }
        val conflicts = visibleTasks.indices.any { i ->
            val a = visibleTasks[i]
            visibleTasks.drop(i + 1).any { b ->
                a.start != a.end && b.start != b.end && a.start < b.end && b.start < a.end
            }
        }
        if (conflicts) Text(stringResource(R.string.ui_088), color = Color(0xFFB66A25), fontSize = 12.sp)
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth > 700.dp) 2 else 1
        LazyVerticalGrid(columns = GridCells.Fixed(columns), verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
            gridItems(tasks, key = { it.id }) { t ->
                var dragDistance by remember(t.id) { mutableFloatStateOf(0f) }
                Card(onClick = { onEdit(t) }, colors = CardDefaults.cardColors(containerColor = cardColor)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.start, fontWeight = FontWeight.Bold, color = Color(0xFF627FE0), modifier = Modifier.width(58.dp))
                        Box(Modifier.width(4.dp).height(38.dp).clip(CircleShape).background(palette[t.color % palette.size]))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            val log = if (t.enabled) recordFor(t, selected) else null
                            val done = log?.done == true
                            Text(t.title + if (t.enabled) "" else "（未启用）", fontWeight = FontWeight.SemiBold,
                                color = if (t.enabled && !done) ink else muted,
                                textDecoration = if (done) TextDecoration.LineThrough else null)
                            Text(if(t.start == t.end) "${t.kind} · ${t.category}" else "${t.end} · ${t.kind} · ${t.category}", fontSize = 12.sp, color = muted)
                            if (t.enabled) {
                                val label = Logic.checkedLabel(log)
                                if (label != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, null, Modifier.size(14.dp), tint = Color(0xFF36A889))
                                        Spacer(Modifier.width(4.dp))
                                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF36A889))
                                        if (log != null && log.actualMinutes > 0)
                                            Text(" · 记录 ${log.actualMinutes} 分钟", fontSize = 11.sp, color = Color(0xFF36A889))
                                    }
                                } else {
                                    Text("未打卡", fontSize = 12.sp, color = muted)
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onMove(t, -1) }) { Icon(Icons.Default.KeyboardArrowUp, "上移", tint = muted) }
                        IconButton(onClick = { onMove(t, 1) }) { Icon(Icons.Default.KeyboardArrowDown, "下移", tint = muted) }
                        Icon(Icons.Default.DragHandle, "拖动排序", tint = muted,
                            modifier = Modifier.pointerInput(t.id) {
                                detectDragGestures(onDragEnd = {
                                    if (abs(dragDistance) > 36f) onMove(t, if (dragDistance < 0) -1 else 1)
                                    dragDistance = 0f
                                }, onDragCancel = { dragDistance = 0f }) { change, amount ->
                                    change.consume(); dragDistance += amount.y
                                }
                            })
                    }
                }
            }
        }
    }
}
        }
