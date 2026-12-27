package com.example.jiaqijielv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LogicTest {
    private val today: LocalDate = LocalDate.of(2026, 12, 27)

    @Test
    fun resolveTasksPrefersDayOverWeekOverDefault() {
        val day = listOf("day")
        val week = listOf("week")
        val defaults = listOf("default")
        assertEquals(day, Logic.resolveTasks(day, week, defaults))
        assertEquals(week, Logic.resolveTasks(null, week, defaults))
        assertEquals(defaults, Logic.resolveTasks(null, null, defaults))
    }

    @Test
    fun streakCountsFromTodayOrYesterday() {
        val days = setOf(today, today.minusDays(1), today.minusDays(2), today.minusDays(4))
        assertEquals(3, Logic.streak(days, today))
        // Today not checked in yet: streak still counts through yesterday.
        assertEquals(3, Logic.streak(days - today, today))
        assertEquals(0, Logic.streak(emptySet(), today))
    }

    @Test
    fun bestStreakFindsLongestRunInWindow() {
        val days = (0..4).map { today.minusDays(it.toLong()) }.toSet() +
            setOf(today.minusDays(10), today.minusDays(11))
        assertEquals(5, Logic.bestStreak(days, today))
    }

    @Test
    fun categoryStatsAggregatesDoneTotalAndMinutes() {
        val study = Task(id = "s", title = "学习", start = "08:00", end = "09:00", category = "学习")
        val run = Task(id = "r", title = "跑步", start = "07:00", end = "07:30", category = "运动")
        val off = Task(id = "x", title = "停用", start = "10:00", end = "11:00",
            category = "学习", enabled = false)
        val byDate = mapOf(today to listOf(study, run, off))
        val logs = listOf(
            LogEntry(today.toString(), "s", done = true, actualMinutes = 50),
            LogEntry(today.toString(), "r", done = false, actualMinutes = 0)
        )
        val stats = Logic.categoryStats(byDate, logs)
        val studyStat = stats.first { it.category == "学习" }
        assertEquals(1, studyStat.done)
        assertEquals(1, studyStat.total) // disabled task excluded
        assertEquals(50, studyStat.minutes)
        val runStat = stats.first { it.category == "运动" }
        assertEquals(0, runStat.done)
        assertEquals(1, runStat.total)
    }

    @Test
    fun mostMissedReturnsTitleOrNull() {
        val a = Task(id = "a", title = "背单词", start = "08:00", end = "08:30")
        val byDate = mapOf(today.minusDays(1) to listOf(a), today to listOf(a))
        assertEquals("背单词", Logic.mostMissed(byDate, emptyList(), today))
        val logs = listOf(
            LogEntry(today.minusDays(1).toString(), "a", done = true),
            LogEntry(today.toString(), "a", done = true)
        )
        assertNull(Logic.mostMissed(byDate, logs, today))
    }

    @Test
    fun validateBackupAcceptsKnownKeysAndRejectsOthers() {
        assertTrue(Logic.validateBackup("JiaqiJielv", 1,
            setOf("tasks", "logs", "day_2026-12-27", "week_1", "review_2026-12-27", "theme_mode")))
        assertFalse(Logic.validateBackup("Other", 1, setOf("tasks")))
        assertFalse(Logic.validateBackup("JiaqiJielv", 2, setOf("tasks")))
        assertFalse(Logic.validateBackup("JiaqiJielv", 1, setOf("tasks", "evil_key")))
    }

    @Test
    fun taskCodecRoundTripsCategoryAndDefaultsOldData() {
        val task = Task(id = "t", title = "游泳", start = "16:00", end = "17:00", category = "运动")
        val decoded = TaskCodec.decode(TaskCodec.encode(listOf(task)))
        assertEquals("运动", decoded[0].category)
        // Old stored JSON without category: inferred from kind.
        val old = """[{"id":"o","title":"学习一","start":"08:30","end":"10:30","kind":"学习","color":0,"metric":"时长","enabled":true}]"""
        assertEquals("学习", TaskCodec.decode(old)[0].category)
    }
}
