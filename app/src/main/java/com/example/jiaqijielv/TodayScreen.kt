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
fun TodayScreen(
    tasks: List<Task>, date: LocalDate, recordFor: (Task, LocalDate) -> LogEntry?,
    onToggle: (Task) -> Unit, onEdit: (Task) -> Unit, onRecord: (Task) -> Unit
) {
    val active = tasks.filter { it.enabled }
    val done = active.count { recordFor(it, date)?.done == true }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF627FE0))) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text(stringResource(R.string.ui_085), color = Color.White.copy(alpha=.85f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$done", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.ui_086, active.size), color = Color.White)
                    Spacer(Modifier.weight(1f))
                    Text("${if(active.isEmpty()) 0 else done * 100 / active.size}%", color = Color.White, fontSize = 22.sp)
                }
                LinearProgressIndicator(progress = { if(active.isEmpty()) 0f else done.toFloat()/active.size },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = Color.White, trackColor = Color.White.copy(alpha=.25f))
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
            items(active, key = { it.id }) { task ->
                val log = recordFor(task, date)
                Box(Modifier.animateItem()) {
                    TaskCard(task, log, onToggle = { onToggle(task) }, onEdit = { onEdit(task) }, onRecord = { onRecord(task) })
                }
            }
        }
    }
}
}
