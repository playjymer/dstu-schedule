package ru.dstu.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dstu.schedule.data.local.LessonEntity
import ru.dstu.schedule.data.local.ScheduleOwnerKey
import ru.dstu.schedule.domain.LessonType
import ru.dstu.schedule.domain.ScheduleEngine
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleEngineTest {

    private val zone = ScheduleEngine.MOSCOW_ZONE

    private fun lesson(
        code: Long,
        date: String,
        start: String,
        end: String,
        subject: String,
        subgroup: Int = 0,
        number: Int = 1,
        type: LessonType = LessonType.LECTURE,
        aud: String = "1-305",
        groupName: String = "ВИС11",
        ownerKey: String = ScheduleOwnerKey.group(73335)
    ): LessonEntity {
        val startLdt = LocalDateTime.parse("${date}T$start:00")
        val endLdt = LocalDateTime.parse("${date}T$end:00")
        return LessonEntity(
            uniqueKey = "${ownerKey}_${code}_${date}_${start}_${subgroup}_$groupName",
            code = code,
            ownerKey = ownerKey,
            groupName = groupName,
            teacherId = 237,
            teacherPosition = "Доц.",
            dateIso = date,
            startIso = startLdt.toString(),
            endIso = endLdt.toString(),
            startEpochMillis = startLdt.atZone(zone).toInstant().toEpochMilli(),
            endEpochMillis = endLdt.atZone(zone).toInstant().toEpochMilli(),
            startTime = start,
            endTime = end,
            lessonNumber = number,
            subgroup = subgroup,
            rawDiscipline = subject,
            cleanSubject = subject,
            lessonType = type.name,
            teacherShort = "Иванов И. И.",
            teacherFull = "Иванов Иван Иванович",
            auditorium = aud,
            isReplacement = false,
            weekType = 17
        )
    }

    private fun millis(dateTime: String): Long =
        LocalDateTime.parse(dateTime).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun calculatesOngoingAndNextWithBreak() {
        val items = listOf(
            lesson(1, "2026-12-23", "10:15", "11:50", "Физика", number = 2, aud = "8-322"),
            lesson(2, "2026-12-23", "12:00", "13:35", "Дискретная математика", number = 3, type = LessonType.PRACTICE, aud = "1-305")
        )

        val snap = ScheduleEngine.calculate(
            lessons = items,
            subgroupFilter = 0,
            showNextDuringCurrent = false,
            nowMillis = millis("2026-12-23T11:00:00")
        )

        assertTrue(snap.isPrimaryOngoing)
        assertEquals("Физика", snap.displayPrimary?.primary?.cleanSubject)
        assertEquals("Дискретная математика", snap.displaySecondary?.primary?.cleanSubject)
        assertEquals("Сейчас идёт", snap.primaryStatusLabel)
        assertEquals("Ещё 50 мин", snap.primaryDetailLabel)
        assertEquals("Перерыв 10 мин", snap.gapBetweenLabel)
        assertTrue(snap.progressFraction in 0.45f..0.50f)
        assertTrue(snap.nextAfterPrimaryHint.contains("12:00"))
    }

    @Test
    fun showNextDuringCurrentSkipsToNextClass() {
        val items = listOf(
            lesson(1, "2026-12-23", "10:15", "11:50", "Физика", number = 2),
            lesson(2, "2026-12-23", "12:00", "13:35", "Дискретная математика", number = 3),
            lesson(3, "2026-12-23", "14:15", "15:50", "Алгебра", number = 4)
        )

        val snap = ScheduleEngine.calculate(
            lessons = items,
            subgroupFilter = 0,
            showNextDuringCurrent = true,
            nowMillis = millis("2026-12-23T11:00:00")
        )

        assertFalse(snap.isPrimaryOngoing)
        assertEquals("Дискретная математика", snap.displayPrimary?.primary?.cleanSubject)
        assertEquals("Алгебра", snap.displaySecondary?.primary?.cleanSubject)
        assertEquals("Через 1 ч", snap.primaryStatusLabel)
        assertEquals("Окно 40 мин", snap.gapBetweenLabel)
        assertTrue(snap.primaryDetailLabel.contains("Физика"))
    }

    @Test
    fun filtersSubgroupAndMergesParallelSlots() {
        val items = listOf(
            lesson(1, "2026-12-23", "10:15", "11:50", "Английский язык", subgroup = 1, aud = "1-201"),
            lesson(2, "2026-12-23", "10:15", "11:50", "Информатика", subgroup = 2, aud = "1-202"),
            lesson(3, "2026-12-23", "12:00", "13:35", "История России", subgroup = 0, aud = "1-353")
        )

        val filteredSub2 = ScheduleEngine.calculate(
            lessons = items,
            subgroupFilter = 2,
            showNextDuringCurrent = false,
            nowMillis = millis("2026-12-23T09:00:00")
        )
        assertEquals("Информатика", filteredSub2.displayPrimary?.primary?.cleanSubject)
        assertEquals(0, filteredSub2.displayPrimary?.parallel?.size)
        assertEquals("История России", filteredSub2.displaySecondary?.primary?.cleanSubject)

        val allMerged = ScheduleEngine.calculate(
            lessons = items,
            subgroupFilter = 0,
            showNextDuringCurrent = false,
            nowMillis = millis("2026-12-23T09:00:00")
        )
        assertNotNull(allMerged.displayPrimary)
        assertEquals(1, allMerged.displayPrimary?.parallel?.size)
    }

    @Test
    fun handlesCrossDayTomorrowTransition() {
        val items = listOf(
            lesson(1, "2026-12-24", "08:30", "10:05", "Физика", number = 1),
            lesson(2, "2026-12-24", "10:15", "11:50", "Алгебра", number = 2)
        )

        val snap = ScheduleEngine.calculate(
            lessons = items,
            subgroupFilter = 0,
            showNextDuringCurrent = false,
            nowMillis = millis("2026-12-23T19:00:00")
        )
        assertEquals("Завтра", snap.primaryStatusLabel)
        assertEquals("Физика", snap.displayPrimary?.primary?.cleanSubject)
        assertEquals("Перерыв 10 мин", snap.gapBetweenLabel)
    }

    @Test
    fun computesTeacherWorkloadStats() {
        val teacherKey = ScheduleOwnerKey.teacher(237)
        val items = listOf(
            // Same stream (same date+time, 2 groups) counts as 1 pair slot
            lesson(1, "2026-12-23", "10:15", "11:50", "История России", groupName = "ВИС11", ownerKey = teacherKey),
            lesson(2, "2026-12-23", "10:15", "11:50", "История России", groupName = "ВИС12", ownerKey = teacherKey),
            lesson(3, "2026-12-23", "12:00", "13:35", "История России", groupName = "ВИС13", ownerKey = teacherKey),
            lesson(4, "2026-12-25", "08:30", "10:05", "Культурология", groupName = "ГЗТ31", ownerKey = teacherKey),
            lesson(5, "2026-12-30", "10:15", "11:50", "История России", groupName = "ВИС11", ownerKey = teacherKey)
        )

        val summary = ScheduleEngine.computeTeacherWorkload(items, LocalDate.parse("2026-12-23"))
        assertEquals(2, summary.todayPairs)
        assertEquals(3, summary.weekPairs)
        assertEquals(4, summary.uniqueGroupsCount)
        assertEquals(4, summary.totalSemesterPairs)
    }

    @Test
    fun formatsDurationsInRussian() {
        assertEquals("18 мин", ScheduleEngine.formatDurationRu(18))
        assertEquals("1 ч", ScheduleEngine.formatDurationRu(60))
        assertEquals("1 ч 05 мин", ScheduleEngine.formatDurationRu(65))
        assertEquals("2 ч 30 мин", ScheduleEngine.formatDurationRu(150))
    }
}
