package com.example.jiaqijielv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDate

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
        return try { TaskCodec.decode(raw) } catch (_: Exception) { defaults().toMutableList() }
    }
    fun saveTasks(tasks: List<Task>) { prefs.edit().putString("tasks", TaskCodec.encode(tasks)).apply() }
    fun tasksFor(date: LocalDate): MutableList<Task> {
        // Priority: per-day override > weekday template > default tasks.
        val raw = prefs.getString("day_" + date.toString(), null)
        val dayOverride = raw?.let { runCatching { TaskCodec.decode(it) }.getOrNull() }
        return Logic.resolveTasks(dayOverride, weekTemplate(date.dayOfWeek.value), tasks()).toMutableList()
    }
    fun saveTasksFor(date: LocalDate, tasks: List<Task>) {
        prefs.edit().putString("day_" + date.toString(), TaskCodec.encode(tasks)).apply()
    }
    // Weekday templates, keyed week_1 (Monday) .. week_7 (Sunday).
    fun weekTemplate(dayOfWeek: Int): MutableList<Task>? {
        val raw = prefs.getString("week_" + dayOfWeek, null) ?: return null
        return try { TaskCodec.decode(raw) } catch (_: Exception) { null }
    }
    fun saveWeekTemplate(dayOfWeek: Int, tasks: List<Task>) {
        prefs.edit().putString("week_" + dayOfWeek, TaskCodec.encode(tasks)).apply()
    }
    fun clearWeekTemplate(dayOfWeek: Int) {
        prefs.edit().remove("week_" + dayOfWeek).apply()
    }
    fun hasWeekTemplate(dayOfWeek: Int) = prefs.contains("week_" + dayOfWeek)
    fun resetAllSchedules() {
        val edit = prefs.edit().putString("tasks", TaskCodec.encode(defaults()))
        prefs.all.keys.filter { it.startsWith("day_") || it.startsWith("week_") }.forEach { edit.remove(it) }
        edit.apply()
    }
    fun applyTasksToRange(tasks: List<Task>, from: LocalDate, to: LocalDate) {
        if (to.isBefore(from)) return
        val edit = prefs.edit()
        var d = from
        while (!d.isAfter(to)) { edit.putString("day_" + d.toString(), TaskCodec.encode(tasks)); d = d.plusDays(1) }
        edit.apply()
    }
    fun themeMode() = prefs.getString("theme_mode", "system") ?: "system"
    fun setThemeMode(mode: String) { prefs.edit().putString("theme_mode", mode).apply() }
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
            val dataKeys = mutableSetOf<String>()
            data.keys().forEach { dataKeys.add(it) }
            if (!Logic.validateBackup(root.optString("app"), root.optInt("version"), dataKeys)) return false
            val edit = prefs.edit()
            prefs.all.keys.filter { it != "alarm_ids" }.forEach { edit.remove(it) }
            val keys = data.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == "alarm_ids") continue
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
            Task(id="default-wake", title="起床", start="07:00", end="07:00", kind="时间点", color=0, metric="准时", category="生活"),
            Task(id="default-morning-exercise", title="晨间运动", start="07:10", end="07:40", kind="运动", color=1, metric="时长", category="运动"),
            Task(id="default-breakfast", title="早餐", start="07:40", end="08:10", kind="用餐", color=2, category="生活"),
            Task(id="default-study-1", title="学习一", start="08:30", end="10:30", kind="学习", color=0, metric="时长", category="学习"),
            Task(id="default-duolingo", title="多邻国", start="10:40", end="10:55", kind="语言", color=3, metric="完成", category="学习"),
            Task(id="default-study-2", title="学习二", start="11:00", end="12:00", kind="学习", color=0, metric="时长", category="学习"),
            Task(id="default-lunch-rest", title="午餐与休息", start="12:00", end="13:00", kind="用餐", color=2, category="生活"),
            Task(id="default-free-time", title="自由活动", start="13:00", end="14:00", kind="休息", color=5, category="娱乐"),
            Task(id="default-study-3", title="学习三", start="14:00", end="16:00", kind="学习", color=0, metric="时长", category="学习"),
            Task(id="default-game", title="游戏", start="16:00", end="17:00", kind="娱乐", color=4, metric="时长", category="娱乐"),
            Task(id="default-video", title="刷视频（可选）", start="17:00", end="18:00", kind="娱乐", color=4, metric="时长", enabled=false, category="娱乐"),
            Task(id="default-dinner", title="晚餐", start="18:00", end="19:00", kind="用餐", color=2, category="生活"),
            Task(id="default-reading", title="整理 / 阅读", start="19:00", end="20:30", kind="休息", color=5, category="学习"),
            Task(id="default-sleep", title="睡觉", start="21:00", end="21:00", kind="时间点", color=6, metric="准时", category="生活")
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
