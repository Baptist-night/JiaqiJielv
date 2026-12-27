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
fun ApplyRangeDialog(selected: LocalDate, onDismiss: () -> Unit, onApply: (LocalDate, LocalDate) -> Unit) {
    var from by remember { mutableStateOf(selected.toString()) }
    var to by remember { mutableStateOf(selected.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_024)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ui_025))
                PickerField(stringResource(R.string.ui_026), from, isDate = true) { from = it }
                PickerField(stringResource(R.string.ui_027), to, isDate = true) { to = it }
            }
        },
        confirmButton = { Button(onClick = {
            val a = runCatching { LocalDate.parse(from) }.getOrNull()
            val b = runCatching { LocalDate.parse(to) }.getOrNull()
            if (a != null && b != null && !b.isBefore(a)) onApply(a, b)
        }) { Text(stringResource(R.string.ui_028)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_029)) } }
    )
}

@Composable
fun TaskEditor(initial: Task?, onDismiss: () -> Unit, onSave: (Task) -> Unit, onDelete: () -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var start by remember { mutableStateOf(initial?.start ?: "08:00") }
    var end by remember { mutableStateOf(initial?.end ?: "09:00") }
    var kind by remember { mutableStateOf(initial?.kind ?: "普通") }
    var category by remember { mutableStateOf(initial?.category ?: DEFAULT_CATEGORY) }
    var color by remember { mutableIntStateOf(initial?.color ?: 0) }
    var metric by remember { mutableStateOf(initial?.metric ?: "完成") }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
    var appPackage by remember { mutableStateOf(initial?.appPackage ?: "") }
    var showAppPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val launchableApps = remember {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        ctx.packageManager.queryIntentActivities(intent, 0).map {
            ctx.packageManager.getApplicationLabel(it.activityInfo.applicationInfo).toString() to it.activityInfo.packageName
        }.distinctBy { it.second }.sortedBy { it.first }
    }
    val kinds = listOf("普通","学习","运动","用餐","娱乐","休息","语言","时间点")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if(initial == null) "新增安排" else "编辑安排") },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.ui_030)) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickerField(stringResource(R.string.ui_031), start, Modifier.weight(1f), isDate = false) { start = it }
                    PickerField(stringResource(R.string.ui_032), end, Modifier.weight(1f), isDate = false) { end = it }
                }
                if (error.isNotBlank()) Text(error, color = Color.Red, fontSize = 12.sp)
                Text(stringResource(R.string.ui_033))
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    kinds.forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) }, modifier = Modifier.padding(end = 5.dp)) }
                }
                Text(stringResource(R.string.ui_034))
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    (taskCategories + DEFAULT_CATEGORY).forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c },
                            label = { Text(c) }, modifier = Modifier.padding(end = 5.dp))
                    }
                }
                Text(stringResource(R.string.ui_035))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEachIndexed { i, c ->
                        Box(Modifier.size(27.dp).clip(CircleShape).background(c).clickable { color = i }
                            .padding(2.dp), contentAlignment = Alignment.Center) {
                            if(color == i) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_108), modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(appPackage, { appPackage = it }, label = { Text(stringResource(R.string.ui_036)) },
                    placeholder = { Text(stringResource(R.string.ui_037)) }, singleLine = true)
                TextButton(onClick = { showAppPicker = true }) { Text(stringResource(R.string.ui_038)) }
                Text(stringResource(R.string.ui_109), fontSize = 11.sp, color = muted)
                Text(stringResource(R.string.ui_039))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("完成","时长","准时").forEach { m -> FilterChip(metric == m, { metric = m }, label = { Text(m) }) }
                }
            }
        },
        confirmButton = { Button(onClick = {
            error = when {
                title.isBlank() -> "请填写项目名称"
                !validTime(start) || !validTime(end) -> "时间格式应为 HH:mm，例如 08:30"
                LocalTime.parse(end).isBefore(LocalTime.parse(start)) -> "结束时间不能早于开始时间"
                else -> ""
            }
            if (error.isBlank())
                onSave(Task(id = initial?.id ?: UUID.randomUUID().toString(), title=title.trim(), start=start,
                    end=end, kind=kind, color=color, metric=metric, enabled=enabled, appPackage=appPackage.trim(), category=category))
        }) { Text(stringResource(R.string.ui_040)) } },
        dismissButton = {
            Row {
                if(initial != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.ui_110), color = Color.Red) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_029)) }
            }
        }
    )
    if (showAppPicker) AlertDialog(
        onDismissRequest = { showAppPicker = false },
        title = { Text(stringResource(R.string.ui_041)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(launchableApps) { app ->
                    Row(Modifier.fillMaxWidth().clickable { appPackage = app.second; showAppPicker = false }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(app.first, fontWeight = FontWeight.SemiBold)
                            Text(app.second, color = muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { appPackage = ""; showAppPicker = false }) { Text(stringResource(R.string.ui_042)) } },
        dismissButton = { TextButton(onClick = { showAppPicker = false }) { Text(stringResource(R.string.ui_043)) } }
    )
}

fun validTime(value: String) = try { LocalTime.parse(value); true } catch (_: Exception) { false }

@Composable
fun RecordDialog(task: Task, old: LogEntry?, onClose: () -> Unit, onSave: (Int, String) -> Unit) {
    var minutes by remember { mutableStateOf((old?.actualMinutes ?: task.minutes()).toString()) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ui_121, task.title)) },
        text = {
            Column {
                OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.ui_044)) })
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.ui_045)) })
            }
        },
        confirmButton = { Button(onClick = { onSave(minutes.toIntOrNull() ?: 0, note) }) { Text(stringResource(R.string.ui_046)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.ui_029)) } }
    )
}

@Composable
fun PlanSettings(store: Store, themeMode: String, onThemeMode: (String) -> Unit, onClose: () -> Unit, onReset: () -> Unit, onImported: () -> Unit) {
    var name by remember { mutableStateOf(store.planName()) }
    var from by remember { mutableStateOf(store.from()) }
    var to by remember { mutableStateOf(store.to()) }
    var reminders by remember { mutableStateOf(store.remindersEnabled()) }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    var exactGranted by remember { mutableStateOf(ReminderScheduler.canScheduleExact(ctx)) }
    var hasCrashLog by remember { mutableStateOf(CrashLog.exists(ctx)) }
    val versionLabel = remember {
        runCatching {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
            "版本 " + (info.versionName ?: "?") + " (" + code + ")"
        }.getOrDefault("版本未知")
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactGranted = ReminderScheduler.canScheduleExact(ctx)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var safMessage by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            safMessage = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(store.exportData().toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
                "备份文件已导出"
            }.getOrElse { "导出失败，请重试" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text != null && store.importData(text.trim())) {
                onImported()
            } else {
                safMessage = "备份文件无效，未导入任何数据"
            }
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ui_047)) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.ui_048)) })
                PickerField(stringResource(R.string.ui_026), from, isDate = true) { from = it }
                PickerField(stringResource(R.string.ui_027), to, isDate = true) { to = it }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.ui_111), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.ui_112), color = muted, fontSize = 11.sp)
                    }
                    Switch(checked = reminders, onCheckedChange = { enabled ->
                        reminders = enabled
                        if (enabled && Build.VERSION.SDK_INT >= 33 &&
                            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            (ctx as? Activity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9001)
                        }
                        if (enabled && Build.VERSION.SDK_INT >= 31 && !ReminderScheduler.canScheduleExact(ctx)) {
                            runCatching {
                                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:" + ctx.packageName)))
                            }
                        }
                    })
                }
                Text(stringResource(R.string.ui_113), color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ui_114), fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("system" to stringResource(R.string.ui_131), "light" to stringResource(R.string.ui_132), "dark" to stringResource(R.string.ui_133)).forEach { (mode, label) ->
                        FilterChip(selected = themeMode == mode, onClick = { onThemeMode(mode) },
                            label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        exportLauncher.launch("jiaqijielv-backup.json")
                    }) { Text(stringResource(R.string.ui_049)) }
                    OutlinedButton(onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }) { Text(stringResource(R.string.ui_050)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "假期节律数据备份")
                            putExtra(Intent.EXTRA_TEXT, store.exportData())
                        }
                        ctx.startActivity(Intent.createChooser(intent, "导出假期节律数据"))
                    }) { Text(stringResource(R.string.ui_051)) }
                    OutlinedButton(onClick = { importError = ""; showImport = true }) { Text(stringResource(R.string.ui_052)) }
                }
                if (safMessage.isNotBlank()) Text(safMessage, color = muted, fontSize = 12.sp)
                if (reminders && !exactGranted) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.ui_115), color = muted, fontSize = 12.sp)
                    OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 31) {
                            runCatching {
                                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:" + ctx.packageName)))
                            }
                        }
                        exactGranted = ReminderScheduler.canScheduleExact(ctx)
                    }) { Text(stringResource(R.string.ui_053)) }
                }
                if (hasCrashLog) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.ui_116), color = muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "假期节律崩溃日志")
                                putExtra(Intent.EXTRA_TEXT, CrashLog.read(ctx))
                            }
                            ctx.startActivity(Intent.createChooser(intent, "分享崩溃日志"))
                        }) { Text(stringResource(R.string.ui_054)) }
                        OutlinedButton(onClick = { CrashLog.clear(ctx); hasCrashLog = false }) { Text(stringResource(R.string.ui_055)) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(versionLabel, color = muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        runCatching {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/Baptist-night/JiaqiJielv/releases")))
                        }
                    }) { Text(stringResource(R.string.ui_056)) }
                }
                TextButton(onClick = onReset) { Text(stringResource(R.string.ui_117), color = Color.Red) }
            }
        },
        confirmButton = { Button(onClick = {
            if(runCatching { LocalDate.parse(from).let { a -> LocalDate.parse(to).isBefore(a) } == false }.getOrDefault(false)) {
                store.setPlan(name.ifBlank { "我的假期" }, from, to)
                store.setRemindersEnabled(reminders)
                ReminderScheduler.schedule(ctx, store)
                onClose()
            }
        }) { Text(stringResource(R.string.ui_040)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.ui_043)) } }
    )
    if (showImport) AlertDialog(
        onDismissRequest = { showImport = false },
        title = { Text(stringResource(R.string.ui_057)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ui_118), color = muted)
                OutlinedTextField(
                    importText, { importText = it },
                    label = { Text(stringResource(R.string.ui_058)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp)
                )
                if (importError.isNotBlank()) Text(importError, color = Color.Red, fontSize = 12.sp)
            }
        },
        confirmButton = { Button(onClick = {
            if (store.importData(importText.trim())) {
                showImport = false
                onImported()
            } else {
                importError = "备份文本无效，未导入任何数据"
            }
        }) { Text(stringResource(R.string.ui_059)) } },
        dismissButton = { TextButton(onClick = { showImport = false }) { Text(stringResource(R.string.ui_029)) } }
    )
}

@Composable
fun WeekTemplateDialog(store: Store, onClose: () -> Unit, onChanged: () -> Unit) {
    var dayOfWeek by remember { mutableIntStateOf(LocalDate.now().dayOfWeek.value) }
    var refresh by remember { mutableIntStateOf(0) }
    var templateTasks by remember(dayOfWeek, refresh) {
        mutableStateOf(store.weekTemplate(dayOfWeek) ?: store.tasks())
    }
    var editing by remember { mutableStateOf<Task?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")

    fun persist(list: List<Task>) {
        templateTasks = list.toMutableList()
        store.saveWeekTemplate(dayOfWeek, templateTasks)
        refresh++
        onChanged()
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ui_014)) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.ui_119),
                    color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { day ->
                        FilterChip(
                            selected = dayOfWeek == day,
                            onClick = { dayOfWeek = day },
                            label = { Text("周" + dayNames[day - 1] + if (store.hasWeekTemplate(day)) " ●" else "") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (store.hasWeekTemplate(dayOfWeek)) "周${dayNames[dayOfWeek - 1]}已设模板，下方修改会立即保存。"
                    else "周${dayNames[dayOfWeek - 1]}还没设模板，下方是默认安排，改动后即成为该星期的模板。",
                    color = muted, fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                templateTasks.forEach { t ->
                    Card(
                        onClick = { editing = t; showEditor = true },
                        colors = CardDefaults.cardColors(containerColor = cardColor),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(t.start, fontWeight = FontWeight.Bold, color = Color(0xFF627FE0),
                                modifier = Modifier.width(52.dp))
                            Box(Modifier.width(4.dp).height(34.dp).clip(CircleShape)
                                .background(palette[t.color % palette.size]))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.title + if (t.enabled) "" else "（未启用）", fontWeight = FontWeight.SemiBold,
                                    color = if (t.enabled) ink else muted)
                                Text(if (t.start == t.end) t.kind else "${t.end} · ${t.kind}",
                                    fontSize = 12.sp, color = muted)
                            }
                            IconButton(onClick = {
                                val list = templateTasks.toMutableList()
                                val index = list.indexOfFirst { it.id == t.id }
                                if (index > 0) { val item = list.removeAt(index); list.add(index - 1, item); persist(list) }
                            }) { Icon(Icons.Default.KeyboardArrowUp, "上移", tint = muted) }
                            IconButton(onClick = {
                                val list = templateTasks.toMutableList()
                                val index = list.indexOfFirst { it.id == t.id }
                                if (index >= 0 && index < list.lastIndex) {
                                    val item = list.removeAt(index); list.add(index + 1, item); persist(list)
                                }
                            }) { Icon(Icons.Default.KeyboardArrowDown, "下移", tint = muted) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { editing = null; showEditor = true }) { Text(stringResource(R.string.ui_060)) }
                    if (store.hasWeekTemplate(dayOfWeek)) {
                        TextButton(onClick = {
                            store.clearWeekTemplate(dayOfWeek)
                            refresh++
                            onChanged()
                        }) { Text(stringResource(R.string.ui_120), color = Color.Red) }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onClose) { Text(stringResource(R.string.ui_061)) } }
    )
    if (showEditor) TaskEditor(
        initial = editing,
        onDismiss = { showEditor = false },
        onSave = { task ->
            val list = templateTasks.toMutableList()
            if (editing == null) list.add(task) else {
                val index = list.indexOfFirst { it.id == editing!!.id }
                if (index >= 0) list[index] = task.copy(id = editing!!.id)
            }
            persist(list); showEditor = false
        },
        onDelete = {
            if (editing != null) persist(templateTasks.filterNot { it.id == editing!!.id })
            showEditor = false
        }
    )
}
