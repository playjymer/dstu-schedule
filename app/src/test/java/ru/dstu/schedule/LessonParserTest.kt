package ru.dstu.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dstu.schedule.domain.LessonParser
import ru.dstu.schedule.domain.LessonType

class LessonParserTest {

    @Test
    fun parsesCommonDstuPrefixes() {
        val lec = LessonParser.parse("лек История России", "#008000")
        assertEquals(LessonType.LECTURE, lec.type)
        assertEquals("История России", lec.subject)

        val pr = LessonParser.parse("пр Алгебра и аналитическая геометрия", "#e49400")
        assertEquals(LessonType.PRACTICE, pr.type)
        assertEquals("Алгебра и аналитическая геометрия", pr.subject)

        val lab = LessonParser.parse("лаб Физика", "#800080")
        assertEquals(LessonType.LAB, lab.type)
        assertEquals("Физика", lab.subject)

        val credit = LessonParser.parse("зач Физическая культура и спорт (ОФП1)", "#0000ff")
        assertEquals(LessonType.CREDIT, credit.type)
        assertEquals("Физическая культура и спорт (ОФП1)", credit.subject)

        val graded = LessonParser.parse("зчО Программирование", null)
        assertEquals(LessonType.GRADED_CREDIT, graded.type)
        assertEquals("Программирование", graded.subject)

        val exam = LessonParser.parse("экз Алгебра и аналитическая геометрия", "#ff0000")
        assertEquals(LessonType.EXAM, exam.type)
        assertEquals("Алгебра и аналитическая геометрия", exam.subject)
    }

    @Test
    fun fallsBackToColorWhenPrefixMissing() {
        val parsed = LessonParser.parse("Физика", "#800080")
        assertEquals(LessonType.LAB, parsed.type)
        assertEquals("Физика", parsed.subject)
    }

    @Test
    fun formatsTeacherAndAuditorium() {
        assertEquals("Лемешко Г. Ф.", LessonParser.formatTeacher("Лемешко Г. Ф.", "Лемешко Галина"))
        assertEquals("Токарев Геннадий", LessonParser.formatTeacher("", "Токарев Геннадий"))
        assertEquals("—", LessonParser.formatAuditorium(""))
        assertEquals("8-322", LessonParser.formatAuditorium(" 8-322 "))
    }
}
