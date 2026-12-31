package com.example.jiaqijielv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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
    var selectedDate by rememberSaveable(stateSaver = Saver<LocalDate, String>(save = { it.toString() }, restore = { LocalDate.parse(it) })) { mutableStateOf(LocalDate.now()) }
    var tasks by remember { mutableStateOf(store.tasksFor(selectedDate).toMutableList()) }
    var logs by remember { mutableStateOf(store.logs()) }
    var onboarded by remember { mutableStateOf(store.onboarded()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var showPlan by remember { mutableStateOf(false) }
    var showRecord by remember { mutableStateOf<Task?>(null) }
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    var showApplyRange by remember { mutableStateOf(false) }
    var showWeekTemplates by remember { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf(store.themeMode()) }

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

    RhythmTheme(themeMode) {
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
                            IconButton(onClick = { showPlan = true }) { Icon(Icons.Default.Settings, stringResource(R.string.ui_001)) }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = bg)
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = cardColor) {
                        listOf(stringResource(R.string.ui_062), stringResource(R.string.ui_063), stringResource(R.string.ui_064), stringResource(R.string.ui_065)).forEachIndexed { i, label ->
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
                    ) { Icon(Icons.Default.Add, stringResource(R.string.ui_002)) }
                }
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when (tab) {
                        0 -> TodayScreen(
                            tasks, selectedDate, ::recordFor,
                            onToggle = { task ->
                                val old = recordFor(task)
                                val next = logs.filterNot { it.date == selectedDate.toString() && it.taskId == task.id }.toMutableList()
                                next.add(Logic.toggleLog(old, selectedDate, task, java.time.LocalTime.now()))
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
                            recordFor = ::recordFor,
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
            next.add(Logic.recordLog(recordFor(task), selectedDate, task, minutes, note, java.time.LocalTime.now()))
            persistLogs(next); showRecord = null
        })
    }
    if (showPlan) PlanSettings(store, themeMode = themeMode, onThemeMode = { mode ->
        themeMode = mode; store.setThemeMode(mode)
    }, onClose = { showPlan = false }, onReset = {
        store.resetAllSchedules(); tasks = store.tasksFor(selectedDate)
        persistLogs(emptyList()); ReminderScheduler.schedule(context, store); RhythmWidget.updateAll(context, store); showPlan = false
    }, onImported = {
        selectedDate = LocalDate.now(); tasks = store.tasksFor(selectedDate); logs = store.logs()
        onboarded = store.onboarded(); themeMode = store.themeMode()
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
