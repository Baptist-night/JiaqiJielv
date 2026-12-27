package com.example.jiaqijielv

import android.app.AppOpsManager
import android.app.Activity
import android.os.Build
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

private val palette = listOf(
    Color(0xFF6688E8), Color(0xFF36A889), Color(0xFFF0A44B),
    Color(0xFFAA83D8), Color(0xFFE47D91), Color(0xFF58AFC4),
    Color(0xFF82939F), Color(0xFFCC9B65)
)
private val bg = Color(0xFFF4F6FB)
private val ink = Color(0xFF20283A)
private val muted = Color(0xFF7C879B)

data class Task(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val start: String,
    val end: String,
    val kind: String = "普通",
    val color: Int = 0,
    val metric: String = "完成",
    val enabled: Boolean = true,
    val appPackage: String = ""
) {
    fun minutes(): Int = try {
        val a = LocalTime.parse(start); val b = LocalTime.parse(end)
        ((b.toSecondOfDay() - a.toSecondOfDay()) / 60).coerceAtLeast(0)
    } catch (_: Exception) { 0 }
}

data class LogEntry(
    val date: String,
    val taskId: String,
    val done: Boolean,
    val actualMinutes: Int = 0,
    val note: String = ""
)

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("holiday_rhythm", Context.MODE_PRIVATE)
    fun onboarded() = prefs.getBoolean("onboarded", false)
    fun setOnboarded(v: Boolean) = prefs.edit().putBoolean("onboarded", v).apply()
    fun planName() = prefs.getString("plan_name", "我的假期") ?: "我的假期"
    fun setPlan(name: String, from: String, to: String) {
        prefs.edit().putString("plan_name", name).putString("from", from).putString("to", to).apply()
    }
    fun from() = prefs.getString("from", LocalDate.now().toString()) ?: LocalDate.now().toString()
    fun to() = prefs.getString("to", LocalDate.now().plusMonths(1).toString()) ?: LocalDate.now().plusMonths(1).toString()

    fun tasks(): MutableList<Task> {
        val raw = prefs.getString("tasks", null) ?: run {
            val initial = defaults()
            saveTasks(initial)
            return initial.toMutableList()
        }
        return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Task(o.optString("id"), o.optString("title"), o.optString("start"),
                    o.optString("end"), o.optString("kind"), o.optInt("color"),
                    o.optString("metric", "完成"), o.optBoolean("enabled", true), o.optString("appPackage", ""))
            }
        } catch (_: Exception) { defaults().toMutableList() }
    }
    private fun encodeTasks(tasks: List<Task>): String {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(JSONObject().put("id", t.id).put("title", t.title).put("start", t.start)
                .put("end", t.end).put("kind", t.kind).put("color", t.color)
                .put("metric", t.metric).put("enabled", t.enabled).put("appPackage", t.appPackage))
        }
        return arr.toString()
    }
    private fun decodeTasks(raw: String): MutableList<Task> {
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Task(o.optString("id"), o.optString("title"), o.optString("start"),
                o.optString("end"), o.optString("kind"), o.optInt("color"),
                o.optString("metric", "完成"), o.optBoolean("enabled", true), o.optString("appPackage", ""))
        }
    }
    fun saveTasks(tasks: List<Task>) { prefs.edit().putString("tasks", encodeTasks(tasks)).apply() }
    fun tasksFor(date: LocalDate): MutableList<Task> {
        // Priority: per-day override > weekday template > default tasks.
        val raw = prefs.getString("day_" + date.toString(), null)
        if (raw != null) return try { decodeTasks(raw) } catch (_: Exception) { tasks() }
        return weekTemplate(date.dayOfWeek.value) ?: tasks()
    }
    fun saveTasksFor(date: LocalDate, tasks: List<Task>) {
        prefs.edit().putString("day_" + date.toString(), encodeTasks(tasks)).apply()
    }
    // Weekday templates, keyed week_1 (Monday) .. week_7 (Sunday).
    fun weekTemplate(dayOfWeek: Int): MutableList<Task>? {
        val raw = prefs.getString("week_" + dayOfWeek, null) ?: return null
        return try { decodeTasks(raw) } catch (_: Exception) { null }
    }
    fun saveWeekTemplate(dayOfWeek: Int, tasks: List<Task>) {
        prefs.edit().putString("week_" + dayOfWeek, encodeTasks(tasks)).apply()
    }
    fun clearWeekTemplate(dayOfWeek: Int) {
        prefs.edit().remove("week_" + dayOfWeek).apply()
    }
    fun hasWeekTemplate(dayOfWeek: Int) = prefs.contains("week_" + dayOfWeek)
    fun resetAllSchedules() {
        val edit = prefs.edit().putString("tasks", encodeTasks(defaults()))
        prefs.all.keys.filter { it.startsWith("day_") || it.startsWith("week_") }.forEach { edit.remove(it) }
        edit.apply()
    }
    fun applyTasksToRange(tasks: List<Task>, from: LocalDate, to: LocalDate) {
        if (to.isBefore(from)) return
        val edit = prefs.edit()
        var d = from
        while (!d.isAfter(to)) { edit.putString("day_" + d.toString(), encodeTasks(tasks)); d = d.plusDays(1) }
        edit.apply()
    }
    fun remindersEnabled() = prefs.getBoolean("reminders_enabled", false)
    fun setRemindersEnabled(value: Boolean) { prefs.edit().putBoolean("reminders_enabled", value).apply() }
    fun saveReview(date: LocalDate, review: String, weekly: Boolean = false) {
        prefs.edit().putString(reviewKey(date, weekly), review).apply()
    }
    fun review(date: LocalDate, weekly: Boolean = false) = prefs.getString(reviewKey(date, weekly), "") ?: ""
    private fun reviewKey(date: LocalDate, weekly: Boolean): String =
        if (weekly) "review_week_" + date.with(java.time.DayOfWeek.MONDAY) else "review_" + date

    fun exportData(): String {
        val data = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (key != "alarm_ids" && (value is String || value is Boolean)) data.put(key, value)
        }
        return JSONObject().put("app", "JiaqiJielv").put("version", 1).put("data", data).toString(2)
    }

    fun importData(raw: String): Boolean {
        return try {
            val root = JSONObject(raw)
            if (root.optString("app") != "JiaqiJielv" || root.optInt("version") != 1) return false
            val data = root.getJSONObject("data")
            val edit = prefs.edit()
            prefs.all.keys.filter { it != "alarm_ids" }.forEach { edit.remove(it) }
            val keys = data.keys()
            val allowedKeys = setOf("onboarded", "plan_name", "from", "to", "tasks", "logs", "reminders_enabled")
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == "alarm_ids") continue
                if (key !in allowedKeys && !key.startsWith("day_") && !key.startsWith("week_") && !key.startsWith("review_")) return false
                when (val value = data.get(key)) {
                    is String -> edit.putString(key, value)
                    is Boolean -> edit.putBoolean(key, value)
                    else -> return false
                }
            }
            edit.apply()
            true
        } catch (_: Exception) { false }
    }
    fun logs(): MutableList<LogEntry> {
        val raw = prefs.getString("logs", "[]") ?: "[]"
        return try {
            val a = JSONArray(raw)
            MutableList(a.length()) { i ->
                val o = a.getJSONObject(i)
                LogEntry(o.getString("date"), o.getString("taskId"), o.getBoolean("done"),
                    o.optInt("actualMinutes"), o.optString("note"))
            }
        } catch (_: Exception) { mutableListOf() }
    }
    fun saveLogs(logs: List<LogEntry>) {
        val a = JSONArray()
        logs.forEach { l -> a.put(JSONObject().put("date", l.date).put("taskId", l.taskId)
            .put("done", l.done).put("actualMinutes", l.actualMinutes).put("note", l.note)) }
        prefs.edit().putString("logs", a.toString()).apply()
    }
    companion object {
        fun defaults() = listOf(
            Task(id="default-wake", title="起床", start="07:00", end="07:00", kind="时间点", color=0, metric="准时"),
            Task(id="default-morning-exercise", title="晨间运动", start="07:10", end="07:40", kind="运动", color=1, metric="时长"),
            Task(id="default-breakfast", title="早餐", start="07:40", end="08:10", kind="用餐", color=2),
            Task(id="default-study-1", title="学习一", start="08:30", end="10:30", kind="学习", color=0, metric="时长"),
            Task(id="default-duolingo", title="多邻国", start="10:40", end="10:55", kind="语言", color=3, metric="完成"),
            Task(id="default-study-2", title="学习二", start="11:00", end="12:00", kind="学习", color=0, metric="时长"),
            Task(id="default-lunch-rest", title="午餐与休息", start="12:00", end="13:00", kind="用餐", color=2),
            Task(id="default-free-time", title="自由活动", start="13:00", end="14:00", kind="休息", color=5),
            Task(id="default-study-3", title="学习三", start="14:00", end="16:00", kind="学习", color=0, metric="时长"),
            Task(id="default-game", title="游戏", start="16:00", end="17:00", kind="娱乐", color=4, metric="时长"),
            Task(id="default-video", title="刷视频（可选）", start="17:00", end="18:00", kind="娱乐", color=4, metric="时长", enabled=false),
            Task(id="default-dinner", title="晚餐", start="18:00", end="19:00", kind="用餐", color=2),
            Task(id="default-reading", title="整理 / 阅读", start="19:00", end="20:30", kind="休息", color=5),
            Task(id="default-sleep", title="睡觉", start="21:00", end="21:00", kind="时间点", color=6, metric="准时")
        )
    }
}

object CrashLog {
    private const val MAX_BYTES = 50 * 1024
    fun file(context: Context) = File(context.filesDir, "crash.log")
    fun exists(context: Context) = file(context).let { it.exists() && it.length() > 0 }
    fun read(context: Context): String = runCatching { file(context).readText() }.getOrDefault("")
    fun clear(context: Context) { runCatching { file(context).delete() } }
    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val entry = "\n=== " + java.time.LocalDateTime.now() + " thread=" + thread.name + " ===\n" + trace
                val f = file(appContext)
                val old = if (f.exists()) f.readText() else ""
                var combined = old + entry
                if (combined.length > MAX_BYTES) combined = combined.takeLast(MAX_BYTES)
                f.writeText(combined)
            }
            if (previous != null) previous.uncaughtException(thread, error)
            else { android.os.Process.killProcess(android.os.Process.myPid()); System.exit(1) }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        val store = Store(this)
        ReminderScheduler.schedule(this, store)
        RhythmWidget.updateAll(this, store)
        setContent { RhythmApp(store) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhythmApp(store: Store) {
    val context = LocalContext.current
    var tasks by remember { mutableStateOf(store.tasksFor(LocalDate.now()).toMutableList()) }
    var logs by remember { mutableStateOf(store.logs()) }
    var onboarded by remember { mutableStateOf(store.onboarded()) }
    var tab by remember { mutableIntStateOf(0) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var showPlan by remember { mutableStateOf(false) }
    var showRecord by remember { mutableStateOf<Task?>(null) }
    var weekOffset by remember { mutableIntStateOf(0) }
    var showApplyRange by remember { mutableStateOf(false) }
    var showWeekTemplates by remember { mutableStateOf(false) }

    fun persistTasks(list: List<Task>) {
        tasks = list.toMutableList(); store.saveTasksFor(selectedDate, tasks)
        if (selectedDate == LocalDate.now()) RhythmWidget.updateAll(context, store)
        ReminderScheduler.schedule(context, store)
    }
    fun selectDay(day: LocalDate) { selectedDate = day; tasks = store.tasksFor(day) }
    fun persistLogs(list: List<LogEntry>) {
        logs = list.toMutableList(); store.saveLogs(logs)
        RhythmWidget.updateAll(context, store)
    }
    fun recordFor(task: Task, date: LocalDate = selectedDate) = logs.lastOrNull { it.date == date.toString() && it.taskId == task.id }

    MaterialTheme(
        colorScheme = lightColorScheme(primary = Color(0xFF627FE0), background = bg, surface = Color.White)
    ) {
        if (!onboarded) {
            Onboarding(
                store = store,
                onFinish = { name, from, to ->
                    store.setPlan(name, from, to)
                    onboarded = true
                    store.setOnboarded(true)
                }
            )
        } else {
            Scaffold(
                containerColor = bg,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(store.planName(), fontWeight = FontWeight.Bold, color = ink)
                                Text(selectedDate.format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE")),
                                    fontSize = 12.sp, color = muted)
                            }
                        },
                        actions = {
                            IconButton(onClick = { showPlan = true }) { Icon(Icons.Default.Settings, "设置") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = bg)
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        listOf("今日", "日程", "统计", "AI总结").forEachIndexed { i, label ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = {
                                    tab = i
                                    if (i == 0) selectDay(LocalDate.now())
                                },
                                icon = {
                                    Icon(when(i) {
                                        0 -> Icons.Default.Today
                                        1 -> Icons.Default.CalendarMonth
                                        2 -> Icons.Default.Insights
                                        else -> Icons.Default.AutoAwesome
                                    }, null)
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (tab == 0 || tab == 1) FloatingActionButton(
                        onClick = { editing = null; showEditor = true },
                        containerColor = Color(0xFF627FE0), contentColor = Color.White
                    ) { Icon(Icons.Default.Add, "添加任务") }
                }
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when (tab) {
                        0 -> TodayScreen(
                            tasks, selectedDate, ::recordFor,
                            onToggle = { task ->
                                val old = recordFor(task)
                                val next = logs.filterNot { it.date == selectedDate.toString() && it.taskId == task.id }.toMutableList()
                                next.add(LogEntry(selectedDate.toString(), task.id, !(old?.done ?: false),
                                    old?.actualMinutes ?: task.minutes(), old?.note ?: ""))
                                persistLogs(next)
                            },
                            onEdit = { editing = it; showEditor = true },
                            onRecord = { showRecord = it }
                        )
                        1 -> ScheduleScreen(
                            tasks, selectedDate, weekOffset,
                            onDate = { selectDay(it) },
                            onWeek = { delta -> weekOffset = 0; selectDay(selectedDate.plusWeeks(delta.toLong())) },
                            onEdit = { editing = it; showEditor = true },
                            daySummary = { day ->
                                val dayTasks = store.tasksFor(day).filter { it.enabled }
                                val enabledIds = dayTasks.map { it.id }.toSet()
                                val doneCount = logs.count {
                                    it.date == day.toString() && it.done && it.taskId in enabledIds
                                }
                                doneCount to dayTasks.size
                            },
                            onMove = { task, delta ->
                                val list = tasks.toMutableList(); val index = list.indexOfFirst { it.id == task.id }
                                val target = index + delta
                                if (index >= 0 && target in list.indices) {
                                    val item = list.removeAt(index); list.add(target, item); persistTasks(list)
                                }
                            },
                            onApplyRange = { showApplyRange = true },
                            onWeekTemplates = { showWeekTemplates = true },
                            onDefaultTemplate = { persistTasks(Store.defaults()) }
                        )
                        2 -> StatsScreen(tasks, logs, selectedDate, store)
                        else -> AiScreen(tasks, logs, selectedDate, store.planName(), context, store)
                    }
                }
            }
        }
    }

    if (showEditor) TaskEditor(
        initial = editing,
        onDismiss = { showEditor = false },
        onSave = { task ->
            val list = tasks.toMutableList()
            if (editing == null) list.add(task) else {
                val index = list.indexOfFirst { it.id == editing!!.id }
                if (index >= 0) list[index] = task.copy(id = editing!!.id)
            }
            persistTasks(list); showEditor = false
        },
        onDelete = {
            if (editing != null) persistTasks(tasks.filterNot { it.id == editing!!.id })
            showEditor = false
        }
    )
    showRecord?.let { task ->
        RecordDialog(task, recordFor(task), onClose = { showRecord = null }, onSave = { minutes, note ->
            val next = logs.filterNot { it.date == selectedDate.toString() && it.taskId == task.id }.toMutableList()
            next.add(LogEntry(selectedDate.toString(), task.id, true, minutes, note))
            persistLogs(next); showRecord = null
        })
    }
    if (showPlan) PlanSettings(store, onClose = { showPlan = false }, onReset = {
        store.resetAllSchedules(); tasks = store.tasksFor(selectedDate)
        persistLogs(emptyList()); ReminderScheduler.schedule(context, store); RhythmWidget.updateAll(context, store); showPlan = false
    }, onImported = {
        selectedDate = LocalDate.now(); tasks = store.tasksFor(selectedDate); logs = store.logs()
        onboarded = store.onboarded()
        ReminderScheduler.schedule(context, store); RhythmWidget.updateAll(context, store); showPlan = false
    })
    if (showApplyRange) ApplyRangeDialog(selectedDate, onDismiss = { showApplyRange = false }, onApply = { from, to ->
        store.applyTasksToRange(tasks, from, to); showApplyRange = false
    })
    if (showWeekTemplates) WeekTemplateDialog(store, onClose = { showWeekTemplates = false }, onChanged = {
        tasks = store.tasksFor(selectedDate)
        ReminderScheduler.schedule(context, store); RhythmWidget.updateAll(context, store)
    })
}

@Composable
fun Onboarding(store: Store, onFinish: (String, String, String) -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("我的假期") }
    var from by remember { mutableStateOf(LocalDate.now().toString()) }
    var to by remember { mutableStateOf(LocalDate.now().plusMonths(1).toString()) }
    val titles = listOf("创建假期计划", "选择日程项目", "安排你的一天", "试一试 AI 总结")
    var guideStep by remember { mutableIntStateOf(0) }
    val guideCtx = LocalContext.current
    Column(Modifier.fillMaxSize().background(bg).padding(24.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("假期节律", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ink)
            Text("把想做的事，变成每天看得见的进度。", color = muted)
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) { Box(Modifier.weight(1f).height(5.dp).clip(CircleShape)
                    .background(if (it <= page) Color(0xFF627FE0) else Color(0xFFDDE2EF))) }
            }
            Spacer(Modifier.height(28.dp))
            Text("第 ${page + 1} / 4 步", color = muted)
            Text(titles[page], fontSize = 25.sp, fontWeight = FontWeight.Bold, color = ink)
            Spacer(Modifier.height(20.dp))
            when(page) {
                0 -> {
                    OutlinedTextField(name, { name = it }, label = { Text("假期名称") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(from, { from = it }, label = { Text("开始日期（YYYY-MM-DD）") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(to, { to = it }, label = { Text("结束日期（YYYY-MM-DD）") }, modifier = Modifier.fillMaxWidth())
                    Text("日期格式示例：2026-12-13", color = muted, fontSize = 12.sp)
                }
                1 -> {
                    Text("已为你准备一套默认安排，之后可逐项修改、删除或新增。", color = muted)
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
                    Text("日程可以随时在「日程」页修改。先用默认模板开始，后续支持复制日期和批量安排。", color = muted)
                    Spacer(Modifier.height(16.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("每日目标", fontWeight = FontWeight.Bold)
                            Text("学习 3–5 小时 · 运动 30 分钟 · 多邻国 15 分钟")
                            Text("游戏 1 小时 · 21:00 睡觉")
                        }
                    }
                }
                3 -> {
                    Text("跟着点一遍，就知道每天怎么用。随时可点下方「开始使用」跳过。数据只保存在本机，AI 总结仅在你主动分享时交给所选应用，不需要账号或 API Key。", color = muted)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) { Box(Modifier.weight(1f).height(4.dp).clip(CircleShape)
                            .background(if (it <= guideStep) Color(0xFF36A889) else Color(0xFFDDE2EF))) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp)) {
                            when (guideStep) {
                                0 -> {
                                    Text("第 1 步：今日打卡", fontWeight = FontWeight.Bold)
                                    Text("进入 App 后在「今日」页点任务右侧的圆圈，即可标记完成。先点下面这个示例试试。", color = muted)
                                    Spacer(Modifier.height(10.dp))
                                    Button(onClick = { guideStep = 1 }) { Text("✓ 示例：完成一项任务") }
                                }
                                1 -> {
                                    Text("第 2 步：打开 AI 总结", fontWeight = FontWeight.Bold)
                                    Text("一天结束时，点底部「AI总结」页，那里会根据你的打卡生成一段可分享的总结文本。", color = muted)
                                    Spacer(Modifier.height(10.dp))
                                    Button(onClick = { guideStep = 2 }) { Text("去 AI 总结页看看") }
                                }
                                2 -> {
                                    Text("第 3 步：分享给 AI 应用", fontWeight = FontWeight.Bold)
                                    Text("点下面按钮会打开系统分享面板（和 App 内完全一样），选一个 AI 应用即可让它点评你的一天。现在用示例数据试一次，或跳过。", color = muted)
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
                                        }) { Text("分享示例总结") }
                                        OutlinedButton(onClick = { guideStep = 3 }) { Text("跳过这步") }
                                    }
                                }
                                else -> {
                                    Text("第 4 步：完成", fontWeight = FontWeight.Bold)
                                    Text("就这么简单：白天打卡，晚上分享总结。点下方「开始使用」进入 App。", color = muted)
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
            }) { Text("跳过并开始") }
            Spacer(Modifier.weight(1f))
            if (page > 0) OutlinedButton(onClick = { page-- }) { Text("上一步") }
            Button(onClick = {
                val a = runCatching { LocalDate.parse(from) }.getOrNull()
                val b = runCatching { LocalDate.parse(to) }.getOrNull()
                if (page == 0 && (a == null || b == null || b.isBefore(a))) return@Button
                if (page < 3) page++ else onFinish(name, from, to)
            }) { Text(if (page == 3) "开始使用" else "下一步") }
        }
    }
}

@Composable
fun TodayScreen(
    tasks: List<Task>, date: LocalDate, recordFor: (Task, LocalDate) -> LogEntry?,
    onToggle: (Task) -> Unit, onEdit: (Task) -> Unit, onRecord: (Task) -> Unit
) {
    val active = tasks.filter { it.enabled }
    val done = active.count { recordFor(it, date)?.done == true }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF627FE0))) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("今日完成进度", color = Color.White.copy(alpha=.85f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$done", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Text(" / ${active.size} 项", color = Color.White)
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
                TaskCard(task, log, onToggle = { onToggle(task) }, onEdit = { onEdit(task) }, onRecord = { onRecord(task) })
            }
        }
    }
}

@Composable
fun TaskCard(task: Task, log: LogEntry?, onToggle: () -> Unit, onEdit: () -> Unit, onRecord: () -> Unit) {
    val ctx = LocalContext.current
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).height(52.dp).clip(CircleShape).background(palette[task.color % palette.size]))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(task.title, fontWeight = FontWeight.SemiBold, color = ink)
                Text(if(task.kind == "时间点") task.start else "${task.start} – ${task.end}  ·  ${task.kind}",
                    fontSize = 12.sp, color = muted)
                if (log?.done == true && log.actualMinutes > 0)
                    Text("记录：${log.actualMinutes} 分钟", fontSize = 11.sp, color = Color(0xFF36A889))
            }
            if (task.appPackage.isNotBlank()) IconButton(onClick = {
                val launch = ctx.packageManager.getLaunchIntentForPackage(task.appPackage)
                if (launch != null) ctx.startActivity(launch)
            }) { Icon(Icons.Default.OpenInNew, "打开关联应用", tint = Color(0xFF627FE0)) }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑", tint = muted) }
            if (task.metric == "时长" || task.kind == "运动") {
                IconButton(onClick = onRecord) { Icon(Icons.Default.EditNote, "记录实际情况", tint = Color(0xFF627FE0)) }
            }
            Checkbox(checked = log?.done == true, onCheckedChange = { onToggle() })
        }
    }
}

@Composable
fun ScheduleScreen(
    tasks: List<Task>, selected: LocalDate, weekOffset: Int,
    onDate: (LocalDate) -> Unit, onWeek: (Int) -> Unit, onEdit: (Task) -> Unit,
    daySummary: (LocalDate) -> Pair<Int, Int>,
    onMove: (Task, Int) -> Unit, onApplyRange: () -> Unit, onWeekTemplates: () -> Unit,
    onDefaultTemplate: () -> Unit
) {
    val monday = selected.with(java.time.DayOfWeek.MONDAY).plusWeeks(weekOffset.toLong())
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onWeek(-1) }) { Icon(Icons.Default.ChevronLeft, null) }
            Text("${monday.monthValue}月${monday.dayOfMonth}日 – ${monday.plusDays(6).monthValue}月${monday.plusDays(6).dayOfMonth}日",
                modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            IconButton(onClick = { onWeek(1) }) { Icon(Icons.Default.ChevronRight, null) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            (0..6).forEach { i ->
                val d = monday.plusDays(i.toLong())
                Surface(
                    onClick = { onDate(d) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (d == selected) Color(0xFF627FE0) else Color.White
                ) {
                    Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(listOf("一","二","三","四","五","六","日")[i], color = if(d==selected) Color.White else muted)
                        Text("${d.dayOfMonth}", color = if(d==selected) Color.White else ink, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (0..6).forEach { i ->
                val day = monday.plusDays(i.toLong())
                val summary = daySummary(day)
                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Color.White)
                    .clickable { onDate(day) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(listOf("一","二","三","四","五","六","日")[i], fontSize = 10.sp, color = muted)
                    Text("${summary.first}/${summary.second}", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        color = if (day == selected) Color(0xFF627FE0) else ink)
                    LinearProgressIndicator(progress = { if(summary.second == 0) 0f else (summary.first.toFloat()/summary.second).coerceIn(0f,1f) },
                        modifier = Modifier.padding(horizontal = 5.dp).fillMaxWidth().height(4.dp).clip(CircleShape))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("当天安排", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onWeekTemplates) { Text("周模板") }
            TextButton(onClick = onDefaultTemplate) { Text("默认模板") }
            TextButton(onClick = onApplyRange) { Text("批量复制") }
        }
        val visibleTasks = tasks.filter { it.enabled }
        val conflicts = visibleTasks.indices.any { i ->
            val a = visibleTasks[i]
            visibleTasks.drop(i + 1).any { b ->
                a.start != a.end && b.start != b.end && a.start < b.end && b.start < a.end
            }
        }
        if (conflicts) Text("注意：当前日程存在时间重叠，请检查并调整。", color = Color(0xFFB66A25), fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
            items(tasks, key = { it.id }) { t ->
                var dragDistance by remember(t.id) { mutableFloatStateOf(0f) }
                Card(onClick = { onEdit(t) }, colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.start, fontWeight = FontWeight.Bold, color = Color(0xFF627FE0), modifier = Modifier.width(58.dp))
                        Box(Modifier.width(4.dp).height(38.dp).clip(CircleShape).background(palette[t.color % palette.size]))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(t.title + if (t.enabled) "" else "（未启用）", fontWeight = FontWeight.SemiBold,
                                color = if (t.enabled) ink else muted)
                            Text(if(t.start == t.end) t.kind else "${t.end} · ${t.kind}", fontSize = 12.sp, color = muted)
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
    val monthDays = (1..today.lengthOfMonth()).map { today.withDayOfMonth(it) }.filter { !it.isAfter(today) }
    val monthDone = monthDays.sumOf { doneCount(it) }
    val monthTotal = monthDays.sumOf { enabledCount(it) }
    val monthMinutes = logs.filter { l ->
        l.done && runCatching { LocalDate.parse(l.date) }.getOrNull()?.let {
            it.year == today.year && it.month == today.month && !it.isAfter(today)
        } == true
    }.sumOf { it.actualMinutes }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("本周概览", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("完成任务", "$done 项", Modifier.weight(1f))
            MetricCard("记录时长", "${totalMinutes/60}小时${totalMinutes%60}分", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("学习时长", "${study/60}小时${study%60}分", Modifier.weight(1f))
            MetricCard("运动时长", "${exercise}分钟", Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        Text("每日完成情况", fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
        Text("坚持与趋势", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("连续打卡", "$streak 天", Modifier.weight(1f))
            MetricCard("本月完成率", "${if (monthTotal == 0) 0 else monthDone * 100 / monthTotal}%", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("本月打卡", "$monthDone 项", Modifier.weight(1f))
            MetricCard("本月记录时长", "${monthMinutes / 60}小时${monthMinutes % 60}分", Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Text("近 4 周完成率", fontWeight = FontWeight.SemiBold)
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
                    Text("${monday.monthValue}/${monday.dayOfMonth}周", color = muted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("屏幕使用情况", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("需手动授予 Android「使用情况访问权限」。", color = muted, fontSize = 12.sp)
        val ctx = LocalContext.current
        var usage by remember { mutableStateOf(getUsage(ctx)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("打开授权设置") }
            Button(onClick = { usage = getUsage(ctx) }) { Text("刷新统计") }
        }
        LaunchedEffect(Unit) { usage = getUsage(ctx) }
        if (usage.isNotEmpty()) {
            usage.take(8).forEach { (app, mins) ->
                Text("$app：${mins} 分钟", color = muted, modifier = Modifier.padding(vertical = 2.dp))
            }
        } else {
            Text("尚无可读取记录，授权后重新进入此页查看。", color = muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text(value, color = ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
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
        manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 24*60*60*1000L, end)
            .groupBy { it.packageName }
            .map { (pkg, list) -> pkg to list.sumOf { it.totalTimeInForeground } / 60000 }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(12)
            .map { (pkg, mins) ->
                val label = try {
                    val ai = context.packageManager.getApplicationInfo(pkg, 0)
                    context.packageManager.getApplicationLabel(ai).toString()
                } catch (_: Exception) { pkg }
                label to mins
            }
    } catch (_: Exception) { emptyList() }
}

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
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("AI 日程总结", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !weeklyMode, onClick = {
                if (weeklyMode) { store.saveReview(date, review, true); weeklyMode = false }
            }, label = { Text("每日") })
            FilterChip(selected = weeklyMode, onClick = {
                if (!weeklyMode) { store.saveReview(date, review, false); weeklyMode = true }
            }, label = { Text("每周") })
        }
        Spacer(Modifier.height(8.dp))
        Text("应用不会登录或保存你的 AI 账号。摘要通过系统分享面板发送，由你选择 AI 应用。", color = muted)
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp)) {
                Text(if (weeklyMode) "本周数据摘要" else "今日数据摘要", fontWeight = FontWeight.Bold)
                Text(if (weeklyMode) "打卡 ${weekLogs.count { it.done }} 项 · 实际记录 ${weekLogs.filter { it.done }.sumOf { it.actualMinutes }} 分钟"
                    else "完成 $completed 项 · 学习 ${studyMins} 分钟 · 运动 ${exerciseMins} 分钟", color = muted)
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
        OutlinedTextField(review, { review = it }, modifier = Modifier.fillMaxWidth().weight(1f),
            label = { Text("粘贴 AI 短评与关键词") }, placeholder = { Text("例如：节奏稳定，学习与运动兼顾……") })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { store.saveReview(date, review, weeklyMode) }) { Text("保存点评") }
            Spacer(Modifier.width(10.dp))
            Text("点评保存在本机", fontSize = 11.sp, color = muted)
        }
    }
}

@Composable
fun ApplyRangeDialog(selected: LocalDate, onDismiss: () -> Unit, onApply: (LocalDate, LocalDate) -> Unit) {
    var from by remember { mutableStateOf(selected.toString()) }
    var to by remember { mutableStateOf(selected.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量应用日程") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("将当前日期的全部安排复制到所选日期范围，原范围内已有日程会被覆盖。")
                OutlinedTextField(from, { from = it }, label = { Text("开始日期 YYYY-MM-DD") })
                OutlinedTextField(to, { to = it }, label = { Text("结束日期 YYYY-MM-DD") })
            }
        },
        confirmButton = { Button(onClick = {
            val a = runCatching { LocalDate.parse(from) }.getOrNull()
            val b = runCatching { LocalDate.parse(to) }.getOrNull()
            if (a != null && b != null && !b.isBefore(a)) onApply(a, b)
        }) { Text("应用") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun TaskEditor(initial: Task?, onDismiss: () -> Unit, onSave: (Task) -> Unit, onDelete: () -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var start by remember { mutableStateOf(initial?.start ?: "08:00") }
    var end by remember { mutableStateOf(initial?.end ?: "09:00") }
    var kind by remember { mutableStateOf(initial?.kind ?: "普通") }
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
                OutlinedTextField(title, { title = it }, label = { Text("项目名称") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(start, { start = it }, label = { Text("开始 HH:mm") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(end, { end = it }, label = { Text("结束 HH:mm") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                if (error.isNotBlank()) Text(error, color = Color.Red, fontSize = 12.sp)
                Text("分类")
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    kinds.forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) }, modifier = Modifier.padding(end = 5.dp)) }
                }
                Text("颜色")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEachIndexed { i, c ->
                        Box(Modifier.size(27.dp).clip(CircleShape).background(c).clickable { color = i }
                            .padding(2.dp), contentAlignment = Alignment.Center) {
                            if(color == i) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("加入日程", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(appPackage, { appPackage = it }, label = { Text("关联应用包名（选填）") },
                    placeholder = { Text("选择应用或输入包名") }, singleLine = true)
                TextButton(onClick = { showAppPicker = true }) { Text("从已安装应用中选择") }
                Text("关联后，任务卡片会出现快捷启动按钮。", fontSize = 11.sp, color = muted)
                Text("统计方式")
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
                    end=end, kind=kind, color=color, metric=metric, enabled=enabled, appPackage=appPackage.trim()))
        }) { Text("保存") } },
        dismissButton = {
            Row {
                if(initial != null) TextButton(onClick = onDelete) { Text("删除", color = Color.Red) }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
    if (showAppPicker) AlertDialog(
        onDismissRequest = { showAppPicker = false },
        title = { Text("选择要快捷打开的应用") },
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
        confirmButton = { TextButton(onClick = { appPackage = ""; showAppPicker = false }) { Text("清除关联") } },
        dismissButton = { TextButton(onClick = { showAppPicker = false }) { Text("关闭") } }
    )
}
fun validTime(value: String) = try { LocalTime.parse(value); true } catch (_: Exception) { false }

@Composable
fun RecordDialog(task: Task, old: LogEntry?, onClose: () -> Unit, onSave: (Int, String) -> Unit) {
    var minutes by remember { mutableStateOf((old?.actualMinutes ?: task.minutes()).toString()) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("记录：${task.title}") },
        text = {
            Column {
                OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit) }, label = { Text("实际时长（分钟）") })
                OutlinedTextField(note, { note = it }, label = { Text("备注（选填）") })
            }
        },
        confirmButton = { Button(onClick = { onSave(minutes.toIntOrNull() ?: 0, note) }) { Text("保存记录") } },
        dismissButton = { TextButton(onClick = onClose) { Text("取消") } }
    )
}

@Composable
fun PlanSettings(store: Store, onClose: () -> Unit, onReset: () -> Unit, onImported: () -> Unit) {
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
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("假期设置") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("计划名称") })
                OutlinedTextField(from, { from = it }, label = { Text("开始日期 YYYY-MM-DD") })
                OutlinedTextField(to, { to = it }, label = { Text("结束日期 YYYY-MM-DD") })
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("任务开始提醒", fontWeight = FontWeight.SemiBold)
                        Text("在已启用任务开始时发送通知", color = muted, fontSize = 11.sp)
                    }
                    Switch(checked = reminders, onCheckedChange = { enabled ->
                        reminders = enabled
                        if (enabled && Build.VERSION.SDK_INT >= 33 &&
                            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            (ctx as? Activity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9001)
                        }
                    })
                }
                Text("所有日程与打卡记录仅保存在本设备。", color = muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "假期节律数据备份")
                            putExtra(Intent.EXTRA_TEXT, store.exportData())
                        }
                        ctx.startActivity(Intent.createChooser(intent, "导出假期节律数据"))
                    }) { Text("导出备份") }
                    OutlinedButton(onClick = { importError = ""; showImport = true }) { Text("导入备份") }
                }
                if (reminders && !exactGranted) {
                    Spacer(Modifier.height(8.dp))
                    Text("精确提醒未授权，提醒可能被系统延迟。", color = muted, fontSize = 12.sp)
                    OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 31) {
                            runCatching {
                                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:" + ctx.packageName)))
                            }
                        }
                        exactGranted = ReminderScheduler.canScheduleExact(ctx)
                    }) { Text("去授权精确提醒") }
                }
                if (hasCrashLog) {
                    Spacer(Modifier.height(8.dp))
                    Text("检测到上次运行的崩溃记录，可分享给开发者排查。", color = muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "假期节律崩溃日志")
                                putExtra(Intent.EXTRA_TEXT, CrashLog.read(ctx))
                            }
                            ctx.startActivity(Intent.createChooser(intent, "分享崩溃日志"))
                        }) { Text("分享崩溃日志") }
                        OutlinedButton(onClick = { CrashLog.clear(ctx); hasCrashLog = false }) { Text("清除") }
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
                    }) { Text("检查更新") }
                }
                TextButton(onClick = onReset) { Text("恢复默认日程（会清除打卡记录）", color = Color.Red) }
            }
        },
        confirmButton = { Button(onClick = {
            if(runCatching { LocalDate.parse(from).let { a -> LocalDate.parse(to).isBefore(a) } == false }.getOrDefault(false)) {
                store.setPlan(name.ifBlank { "我的假期" }, from, to)
                store.setRemindersEnabled(reminders)
                ReminderScheduler.schedule(ctx, store)
                onClose()
            }
        }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onClose) { Text("关闭") } }
    )
    if (showImport) AlertDialog(
        onDismissRequest = { showImport = false },
        title = { Text("导入备份") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("粘贴之前导出的备份文本。导入会覆盖当前计划、日程、打卡和点评。", color = muted)
                OutlinedTextField(
                    importText, { importText = it },
                    label = { Text("备份文本") },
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
        }) { Text("覆盖导入") } },
        dismissButton = { TextButton(onClick = { showImport = false }) { Text("取消") } }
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
        title = { Text("周模板") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                Text("为每个星期设置一套安排，到那天自动套用。某一天单独改过的话，以那天的安排为准；没设模板的星期用默认安排。",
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
                        colors = CardDefaults.cardColors(containerColor = Color.White),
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
                    OutlinedButton(onClick = { editing = null; showEditor = true }) { Text("新增项目") }
                    if (store.hasWeekTemplate(dayOfWeek)) {
                        TextButton(onClick = {
                            store.clearWeekTemplate(dayOfWeek)
                            refresh++
                            onChanged()
                        }) { Text("清除该星期模板", color = Color.Red) }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onClose) { Text("完成") } }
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
