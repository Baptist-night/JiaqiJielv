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
fun TaskCard(task: Task, log: LogEntry?, onToggle: () -> Unit, onEdit: () -> Unit, onRecord: () -> Unit) {
    val ctx = LocalContext.current
    val cardAlpha by animateFloatAsState(if (log?.done == true) 0.72f else 1f, label = "cardAlpha")
    val appInfo = remember(task.appPackage) {
        if (task.appPackage.isBlank()) null else runCatching {
            val pm = ctx.packageManager
            val info = pm.getApplicationInfo(task.appPackage, 0)
            pm.getApplicationLabel(info).toString() to pm.getApplicationIcon(info)
        }.getOrNull()
    }
    fun launchApp() {
        val launch = ctx.packageManager.getLaunchIntentForPackage(task.appPackage)
        if (launch != null) ctx.startActivity(launch)
        else android.widget.Toast.makeText(ctx, "关联应用未安装或无法打开", android.widget.Toast.LENGTH_SHORT).show()
    }
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = cardColor),
        modifier = Modifier.alpha(cardAlpha).then(
            if (task.appPackage.isNotBlank()) Modifier.clickable { launchApp() } else Modifier)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(5.dp).height(52.dp).clip(CircleShape).background(palette[task.color % palette.size]))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    val done = log?.done == true
                    Text(task.title, fontWeight = FontWeight.SemiBold,
                        color = if (done) muted else ink,
                        textDecoration = if (done) TextDecoration.LineThrough else null)
                    Text(if(task.kind == "时间点") task.start else "${task.start} – ${task.end}  ·  ${task.kind}",
                        fontSize = 12.sp, color = muted)
                    Text(task.category, fontSize = 10.sp, color = primaryBlue,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp))
                            .background(primaryBlue.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 1.dp))
                    Logic.checkedLabel(log)?.let { label ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, Modifier.size(14.dp), tint = Color(0xFF36A889))
                            Spacer(Modifier.width(4.dp))
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF36A889))
                            if (log != null && log.actualMinutes > 0)
                                Text(" · " + stringResource(R.string.ui_122, log.actualMinutes),
                                    fontSize = 11.sp, color = Color(0xFF36A889))
                        }
                    }
                }
                val checkScale by animateFloatAsState(if (log?.done == true) 1.15f else 1f, spring(dampingRatio = 0.45f), label = "check")
                Checkbox(checked = log?.done == true, onCheckedChange = { onToggle() },
                    modifier = Modifier.scale(checkScale),
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color(0xFF36A889), checkmarkColor = Color.White,
                        uncheckedColor = muted))
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (task.appPackage.isNotBlank()) {
                    Button(onClick = { launchApp() }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        if (appInfo != null) {
                            androidx.compose.ui.viewinterop.AndroidView(
                                factory = { c -> android.widget.ImageView(c).apply { setImageDrawable(appInfo.second) } },
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (appInfo != null) "打开 ${appInfo.first}" else "打开关联应用", fontSize = 13.sp)
                    }
                }
                if (task.metric == "时长" || task.kind == "运动") {
                    OutlinedButton(onClick = onRecord, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Icon(Icons.Default.Timer, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("记录时长", fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                    Icon(Icons.Default.Edit, null, Modifier.size(16.dp), tint = muted)
                    Spacer(Modifier.width(4.dp))
                    Text("编辑", fontSize = 13.sp, color = muted)
                }
            }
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
