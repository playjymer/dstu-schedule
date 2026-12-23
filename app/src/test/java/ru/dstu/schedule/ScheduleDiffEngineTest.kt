package ru.dstu.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dstu.schedule.data.local.LessonEntity
import ru.dstu.schedule.data.local.ScheduleOwnerKey
import ru.dstu.schedule.domain.ChangeKind
import ru.dstu.schedule.domain.LessonType
import ru.dstu.schedule.domain.ScheduleDiffEngine
import ru.dstu.schedule.domain.ScheduleEngine
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleDiffEngineTest {

    private val zone = ScheduleEngine.MOSCOW_ZONE
    private val today = LocalDate.parse("2026-12-23")

    private fun item(
        code: Long,
        date: String,
        start: String,
        subject: String,
        aud: String = "1-305",
        teacher: String = "Иванов И. И.",
        subgroup: Int = 0,
        isReplacement: Boolean = false
    ): LessonEntity {
        val s = LocalDateTime.parse("${date}T$start:00")
        val e = s.plusMinutes(95)
        val owner = ScheduleOwnerKey.group(73335)
        return LessonEntity(
            uniqueKey = "${owner}_${code}_${date}_${start}_$subgroup",
            code = code,
            ownerKey = owner,
            groupName = "ВИС11",
            teacherId = 10,
            teacherPosition = "",
            dateIso = date,
            startIso = s.toString(),
            endIso = e.toString(),
            startEpochMillis = s.atZone(zone).toInstant().toEpochMilli(),
            endEpochMillis = e.atZone(zone).toInstant().toEpochMilli(),
            startTime = start,
            endTime = "${e.hour.toString().padStart(2, '0')}:${e.minute.toString().padStart(2, '0')}",
            lessonNumber = 1,
            subgroup = subgroup,
            rawDiscipline = subject,
            cleanSubject = subject,
            lessonType = LessonType.LECTURE.name,
            teacherShort = teacher,
            teacherFull = teacher,
            auditorium = aud,
            isReplacement = isReplacement,
            weekType = 17
        )
    }

    @Test
    fun returnsEmptyWhenIdentical() {
        val list = listOf(item(1, "2026-12-24", "10:15", "Физика", "8-322"))
        val changes = ScheduleDiffEngine.diff(list, list, subgroupFilter = 0, today = today)
        assertTrue(changes.isEmpty())
    }

    @Test
    fun detectsAddedRemovedReplacedRoomAndTeacherChanges() {
        val oldList = listOf(
            // Past item ignored
            item(1, "2026-12-20", "10:15", "История"),
            // Will be removed
            item(2, "2026-12-23", "08:30", "Информатика"),
            // Will change room
            item(3, "2026-12-24", "10:15", "Физика", aud = "8-322"),
            // Will change teacher
            item(4, "2026-12-24", "12:00", "Алгебра", teacher = "Петров П. П."),
            // Will be replaced by another subject
            item(5, "2026-12-25", "08:30", "Философия", aud = "1-200")
        )
        val newList = listOf(
            // Room changed on future item
            item(3, "2026-12-24", "10:15", "Физика", aud = "1-410"),
            // Teacher changed
            item(4, "2026-12-24", "12:00", "Алгебра", teacher = "Сидоров С. С."),
            // Replaced subject
            item(5, "2026-12-25", "08:30", "Дискретная математика", aud = "2-301", isReplacement = true),
            // Newly added
            item(6, "2026-12-26", "10:15", "Практикум", aud = "7-105")
        )

        val changes = ScheduleDiffEngine.diff(oldList, newList, subgroupFilter = 0, today = today)
        assertEquals(5, changes.size)
        assertEquals(ChangeKind.REMOVED, changes[0].kind)
        assertEquals(ChangeKind.ROOM_CHANGED, changes[1].kind)
        assertTrue(changes[1].summaryLine.contains("8-322 → 1-410"))
        assertEquals(ChangeKind.TEACHER_CHANGED, changes[2].kind)
        assertEquals(ChangeKind.REPLACED, changes[3].kind)
        assertEquals(ChangeKind.ADDED, changes[4].kind)
    }

    @Test
    fun respectsSubgroupFilterAndHorizon() {
        val oldList = listOf(
            item(1, "2026-12-24", "10:15", "Английский", subgroup = 2),
            item(2, "2027-02-01", "10:15", "Далёкая пара")
        )
        val newList = listOf(
            item(1, "2026-12-24", "10:15", "Английский", aud = "9-999", subgroup = 2)
        )
        val changesSub1 = ScheduleDiffEngine.diff(oldList, newList, subgroupFilter = 1, today = today)
        assertTrue(changesSub1.isEmpty())

        val changesSub2 = ScheduleDiffEngine.diff(oldList, newList, subgroupFilter = 2, today = today)
        assertEquals(1, changesSub2.size)
        assertEquals(ChangeKind.ROOM_CHANGED, changesSub2[0].kind)
    }
}
