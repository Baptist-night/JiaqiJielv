package com.example.jiaqijielv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
fun TaskCard(task: Task, log: LogEntry?, onToggle: () -> Unit, onEdit: () -> Unit, onRecord: () -> Unit) {
    val ctx = LocalContext.current
    val cardAlpha by animateFloatAsState(if (log?.done == true) 0.72f else 1f, label = "cardAlpha")
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = cardColor), modifier = Modifier.alpha(cardAlpha)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).height(52.dp).clip(CircleShape).background(palette[task.color % palette.size]))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(task.title, fontWeight = FontWeight.SemiBold, color = ink)
                Text(if(task.kind == "时间点") task.start else "${task.start} – ${task.end}  ·  ${task.kind}",
                    fontSize = 12.sp, color = muted)
                Text(task.category, fontSize = 10.sp, color = primaryBlue,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(primaryBlue.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 1.dp))
                if (log?.done == true && log.actualMinutes > 0)
                    Text(stringResource(R.string.ui_122, log.actualMinutes), fontSize = 11.sp, color = Color(0xFF36A889))
            }
            if (task.appPackage.isNotBlank()) IconButton(onClick = {
                val launch = ctx.packageManager.getLaunchIntentForPackage(task.appPackage)
                if (launch != null) ctx.startActivity(launch)
            }) { Icon(Icons.Default.OpenInNew, "打开关联应用", tint = Color(0xFF627FE0)) }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑", tint = muted) }
            if (task.metric == "时长" || task.kind == "运动") {
                IconButton(onClick = onRecord) { Icon(Icons.Default.EditNote, "记录实际情况", tint = Color(0xFF627FE0)) }
            }
            val checkScale by animateFloatAsState(if (log?.done == true) 1.15f else 1f, spring(dampingRatio = 0.45f), label = "check")
            Checkbox(checked = log?.done == true, onCheckedChange = { onToggle() }, modifier = Modifier.scale(checkScale))
        }
    }
}

@Composable
fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = cardColor), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text(value, color = ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
    }
}
