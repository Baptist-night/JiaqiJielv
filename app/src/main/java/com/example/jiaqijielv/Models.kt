package com.example.jiaqijielv

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

val taskCategories = listOf("学习", "运动", "生活", "娱乐", "其他")
const val DEFAULT_CATEGORY = "未分类"

data class Task(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val start: String,
    val end: String,
    val kind: String = "普通",
    val color: Int = 0,
    val metric: String = "完成",
    val enabled: Boolean = true,
    val appPackage: String = "",
    val category: String = DEFAULT_CATEGORY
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
    val note: String = "",
    /** Local check-in time "HH:mm"; empty for records saved before v1.5.5. */
    val checkedAt: String = ""
)

object LogCodec {
    fun encode(logs: List<LogEntry>): String {
        val arr = JSONArray()
        logs.forEach { l ->
            arr.put(JSONObject().put("date", l.date).put("taskId", l.taskId)
                .put("done", l.done).put("actualMinutes", l.actualMinutes)
                .put("note", l.note).put("checkedAt", l.checkedAt))
        }
        return arr.toString()
    }
    fun decode(raw: String): MutableList<LogEntry> {
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            LogEntry(o.getString("date"), o.getString("taskId"), o.getBoolean("done"),
                o.optInt("actualMinutes"), o.optString("note"), o.optString("checkedAt", ""))
        }
    }
}

/** Infer a category for tasks stored before the category field existed. */
fun inferCategory(kind: String): String = when (kind) {
    "学习", "语言" -> "学习"
    "运动" -> "运动"
    "娱乐" -> "娱乐"
    "用餐", "休息", "时间点" -> "生活"
    else -> DEFAULT_CATEGORY
}

object TaskCodec {
    fun encode(tasks: List<Task>): String {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(JSONObject().put("id", t.id).put("title", t.title).put("start", t.start)
                .put("end", t.end).put("kind", t.kind).put("color", t.color)
                .put("metric", t.metric).put("enabled", t.enabled).put("appPackage", t.appPackage)
                .put("category", t.category))
        }
        return arr.toString()
    }
    fun decode(raw: String): MutableList<Task> {
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val kind = o.optString("kind")
            val category = o.optString("category", "").ifBlank { inferCategory(kind) }
            Task(o.optString("id"), o.optString("title"), o.optString("start"),
                o.optString("end"), kind, o.optInt("color"),
                o.optString("metric", "完成"), o.optBoolean("enabled", true),
                o.optString("appPackage", ""), category)
        }
    }
}

/** Pure logic kept free of Android APIs so it can be unit-tested on the JVM. */
object Logic {
    /** Priority: per-day override > weekday template > default tasks. */
    fun <T> resolveTasks(dayOverride: List<T>?, weekTemplate: List<T>?, defaults: List<T>): List<T> =
        dayOverride ?: weekTemplate ?: defaults

    /** Consecutive days with at least one check-in, ending today (or yesterday if today is empty). */
    fun streak(doneDays: Set<LocalDate>, today: LocalDate): Int {
        var cursor = if (today in doneDays) today else today.minusDays(1)
        var count = 0
        while (count < 365 && cursor in doneDays) { count++; cursor = cursor.minusDays(1) }
        return count
    }

    fun bestStreak(doneDays: Set<LocalDate>, today: LocalDate, windowDays: Int = 90): Int {
        var best = 0
        var run = 0
        var day = today.minusDays(windowDays.toLong() - 1)
        while (!day.isAfter(today)) {
            if (day in doneDays) { run++; if (run > best) best = run } else run = 0
            day = day.plusDays(1)
        }
        return best
    }

    data class CategoryStat(val category: String, val done: Int, val total: Int, val minutes: Int)

    fun categoryStats(tasksByDate: Map<LocalDate, List<Task>>, logs: List<LogEntry>): List<CategoryStat> {
        val done = mutableMapOf<String, Int>()
        val total = mutableMapOf<String, Int>()
        val minutes = mutableMapOf<String, Int>()
        tasksByDate.forEach { (date, tasks) ->
            tasks.filter { it.enabled }.forEach { task ->
                total[task.category] = (total[task.category] ?: 0) + 1
                val log = logs.lastOrNull { it.date == date.toString() && it.taskId == task.id }
                if (log?.done == true) {
                    done[task.category] = (done[task.category] ?: 0) + 1
                    minutes[task.category] = (minutes[task.category] ?: 0) + log.actualMinutes
                }
            }
        }
        return (taskCategories + DEFAULT_CATEGORY).distinct()
            .filter { (total[it] ?: 0) > 0 }
            .map { CategoryStat(it, done[it] ?: 0, total[it] ?: 0, minutes[it] ?: 0) }
    }

    /** Most-missed enabled task title over the given dates, or null if nothing was missed. */
    fun mostMissed(tasksByDate: Map<LocalDate, List<Task>>, logs: List<LogEntry>, upTo: LocalDate): String? {
        val missed = mutableMapOf<String, Int>()
        tasksByDate.forEach { (date, tasks) ->
            if (date.isAfter(upTo)) return@forEach
            tasks.filter { it.enabled }.forEach { task ->
                val log = logs.lastOrNull { it.date == date.toString() && it.taskId == task.id }
                if (log?.done != true) missed[task.title] = (missed[task.title] ?: 0) + 1
            }
        }
        return missed.entries.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
    }

    private val timePattern = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    /** Toggle a check-in, stamping the specific local time when checking in. */
    fun toggleLog(old: LogEntry?, date: LocalDate, task: Task, now: LocalTime): LogEntry {
        val done = !(old?.done ?: false)
        return LogEntry(date.toString(), task.id, done,
            old?.actualMinutes ?: task.minutes(), old?.note ?: "",
            if (done) now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) else "")
    }

    /** Record duration as done, keeping the original check-in time if there is one. */
    fun recordLog(old: LogEntry?, date: LocalDate, task: Task, minutes: Int, note: String, now: LocalTime): LogEntry =
        LogEntry(date.toString(), task.id, true, minutes, note,
            old?.checkedAt?.takeIf { timePattern.matches(it) }
                ?: now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")))

    /** "已打卡 07:03" for checked items, plain "已打卡" for pre-v1.5.5 records, null if unchecked. */
    fun checkedLabel(log: LogEntry?): String? {
        if (log?.done != true) return null
        return if (timePattern.matches(log.checkedAt)) "已打卡 ${log.checkedAt}" else "已打卡"
    }

    fun validateBackup(app: String, version: Int, keys: Set<String>): Boolean {
        if (app != "JiaqiJielv" || version != 1) return false
        val allowed = setOf("onboarded", "plan_name", "from", "to", "tasks", "logs",
            "reminders_enabled", "theme_mode")
        return keys.all { key ->
            key == "alarm_ids" || key in allowed ||
                key.startsWith("day_") || key.startsWith("week_") || key.startsWith("review_")
        }
    }
}
