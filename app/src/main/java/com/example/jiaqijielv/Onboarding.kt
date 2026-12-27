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
fun Onboarding(store: Store, onFinish: (String, String, String) -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("我的假期") }
    var from by remember { mutableStateOf(LocalDate.now().toString()) }
    var to by remember { mutableStateOf(LocalDate.now().plusMonths(1).toString()) }
    val titles = listOf(stringResource(R.string.ui_066), stringResource(R.string.ui_067), stringResource(R.string.ui_068), stringResource(R.string.ui_069))
    var guideStep by remember { mutableIntStateOf(0) }
    val guideCtx = LocalContext.current
    Column(Modifier.fillMaxSize().background(bg).padding(24.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.app_name), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ink)
            Text(stringResource(R.string.ui_070), color = muted)
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) { Box(Modifier.weight(1f).height(5.dp).clip(CircleShape)
                    .background(if (it <= page) Color(0xFF627FE0) else MaterialTheme.colorScheme.surfaceVariant)) }
            }
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.ui_084, page + 1), color = muted)
            Text(titles[page], fontSize = 25.sp, fontWeight = FontWeight.Bold, color = ink)
            Spacer(Modifier.height(20.dp))
            when(page) {
                0 -> {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.ui_003)) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(from, { from = it }, label = { Text(stringResource(R.string.ui_004)) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(to, { to = it }, label = { Text(stringResource(R.string.ui_005)) }, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.ui_071), color = muted, fontSize = 12.sp)
                }
                1 -> {
                    Text(stringResource(R.string.ui_072), color = muted)
                    Spacer(Modifier.height(14.dp))
                    Store.defaults().forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(palette[t.color % palette.size]))
                            Spacer(Modifier.width(10.dp))
                            Text("${t.title}  ${t.start}${if(t.start != t.end) "–${t.end}" else ""}")
                        }
                    }
                }
                2 -> {
                    Text(stringResource(R.string.ui_073), color = muted)
                    Spacer(Modifier.height(16.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = cardColor)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.ui_074), fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.ui_006))
                            Text(stringResource(R.string.ui_007))
                        }
                    }
                }
                3 -> {
                    Text(stringResource(R.string.ui_075), color = muted)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) { Box(Modifier.weight(1f).height(4.dp).clip(CircleShape)
                            .background(if (it <= guideStep) Color(0xFF36A889) else MaterialTheme.colorScheme.surfaceVariant)) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = cardColor)) {
                        Column(Modifier.padding(16.dp)) {
                            when (guideStep) {
                                0 -> {
                                    Text(stringResource(R.string.ui_076), fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.ui_077), color = muted)
                                    Spacer(Modifier.height(10.dp))
                                    Button(onClick = { guideStep = 1 }) { Text(stringResource(R.string.ui_008)) }
                                }
                                1 -> {
                                    Text(stringResource(R.string.ui_078), fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.ui_079), color = muted)
                                    Spacer(Modifier.height(10.dp))
                                    Button(onClick = { guideStep = 2 }) { Text(stringResource(R.string.ui_009)) }
                                }
                                2 -> {
                                    Text(stringResource(R.string.ui_080), fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.ui_081), color = muted)
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val sample = buildString {
                                                appendLine("请根据以下假期日程数据，给我一段几十字的客观、友善短评，并给出3-5个关键词。不要编造数据。")
                                                appendLine("计划：$name；日期：${LocalDate.now()}（示例）")
                                                Store.defaults().take(4).forEach { appendLine("- ${it.title}：已完成；实际30分钟") }
                                            }
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "假期节律今日总结")
                                                putExtra(Intent.EXTRA_TEXT, sample)
                                            }
                                            runCatching { guideCtx.startActivity(Intent.createChooser(intent, "分享今日摘要给 AI")) }
                                            guideStep = 3
                                        }) { Text(stringResource(R.string.ui_010)) }
                                        OutlinedButton(onClick = { guideStep = 3 }) { Text(stringResource(R.string.ui_011)) }
                                    }
                                }
                                else -> {
                                    Text(stringResource(R.string.ui_082), fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.ui_083), color = muted)
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = {
                val a = runCatching { LocalDate.parse(from) }.getOrNull() ?: LocalDate.now()
                val b0 = runCatching { LocalDate.parse(to) }.getOrNull() ?: a.plusMonths(1)
                onFinish(name, a.toString(), (if (b0.isBefore(a)) a.plusMonths(1) else b0).toString())
            }) { Text(stringResource(R.string.ui_012)) }
            Spacer(Modifier.weight(1f))
            if (page > 0) OutlinedButton(onClick = { page-- }) { Text(stringResource(R.string.ui_013)) }
            Button(onClick = {
                val a = runCatching { LocalDate.parse(from) }.getOrNull()
                val b = runCatching { LocalDate.parse(to) }.getOrNull()
                if (page == 0 && (a == null || b == null || b.isBefore(a))) return@Button
                if (page < 3) page++ else onFinish(name, from, to)
            }) { Text(if (page == 3) "开始使用" else "下一步") }
        }
    }
}
