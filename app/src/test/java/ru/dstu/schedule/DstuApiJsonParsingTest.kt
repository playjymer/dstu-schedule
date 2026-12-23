package ru.dstu.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import ru.dstu.schedule.data.remote.DstuApiClient
import ru.dstu.schedule.data.remote.GroupListResponseDto
import ru.dstu.schedule.data.remote.ScheduleResponseDto
import ru.dstu.schedule.data.remote.TeacherListResponseDto
import ru.dstu.schedule.data.remote.YearsResponseDto

class DstuApiJsonParsingTest {

    private val json = DstuApiClient.defaultJson()

    @Test
    fun parsesRealYearsResponse() {
        val payload = """
            {"data":{"years":["2024-2025","2025-2026","2026-2027"],"showPreviousYears":true},"state":1,"msg":"Года","time":4.0}
        """.trimIndent()
        val parsed = json.decodeFromString<YearsResponseDto>(payload)
        assertEquals("2026-2027", parsed.data?.years?.lastOrNull())
    }

    @Test
    fun parsesRealGroupsResponse() {
        val payload = """
            {"data":[{"name":"ВИС11","id":73335,"kurs":1,"facul":"ИиВТ","yearName":"2026-2027","facultyID":34}],"state":1}
        """.trimIndent()
        val parsed = json.decodeFromString<GroupListResponseDto>(payload)
        assertEquals(1, parsed.data.size)
        assertEquals("ВИС11", parsed.data[0].name)
        assertEquals(73335, parsed.data[0].id)
        assertEquals("ИиВТ", parsed.data[0].faculty)
    }

    @Test
    fun parsesRealTeachersResponse() {
        val payload = """
            {"data":[{"name":"Топчий Ирина Викторовна","kaf":"История","id":237,"idFromRasp":false},{"name":"Абаимова Евгения Леонидовна","kaf":null,"id":25195,"idFromRasp":false}],"state":1}
        """.trimIndent()
        val parsed = json.decodeFromString<TeacherListResponseDto>(payload)
        assertEquals(2, parsed.data.size)
        assertEquals(237, parsed.data[0].id)
        assertEquals("Топчий Ирина Викторовна", parsed.data[0].name)
        assertEquals("История", parsed.data[0].department)
        assertEquals(null, parsed.data[1].department)
    }

    @Test
    fun parsesRealScheduleResponseWithCyrillicFields() {
        val payload = """
            {
              "data": {
                "isCyclicalSchedule": false,
                "rasp": [
                  {
                    "код": 402455375,
                    "дата": "2026-12-21T00:00:00",
                    "датаНачала": "2026-12-21T10:15:00",
                    "датаОкончания": "2026-12-21T11:50:00",
                    "перерыв": 10.0,
                    "начало": "10:15",
                    "конец": "11:50",
                    "деньНедели": 1,
                    "день_недели": "Понедельник",
                    "типНедели": 17,
                    "номерПодгруппы": 0,
                    "дисциплина": "зач Физическая культура и спорт (ОФП1)",
                    "преподаватель": "Токарев Геннадий Николаевич",
                    "фиоПреподавателя": "Токарев Г. Н.",
                    "кодПреподавателя": 445,
                    "должность": "Доц.",
                    "аудитория": "Л/А Манеж",
                    "учебныйГод": "2026-2027",
                    "группа": "ВИС11",
                    "номерЗанятия": 2,
                    "замена": false,
                    "цвет": "#0000ff"
                  }
                ],
                "info": {
                  "year": "2026-2027",
                  "curWeekNumber": 17,
                  "curNumNed": 1,
                  "dateUploadingRasp": "2026-12-23T12:55:31",
                  "typesWeek": [
                    {"typeWeekID": 1, "name": "Верхняя неделя", "shortName": "В"}
                  ]
                }
              },
              "state": 1
            }
        """.trimIndent()

        val parsed = json.decodeFromString<ScheduleResponseDto>(payload)
        assertNotNull(parsed.data)
        assertEquals(1, parsed.data!!.rasp.size)
        val item = parsed.data!!.rasp[0]
        assertEquals(402455375L, item.code)
        assertEquals("10:15", item.startTime)
        assertEquals("Л/А Манеж", item.auditorium)
        assertEquals("Токарев Г. Н.", item.teacherShort)
        assertEquals(445, item.teacherId)
        assertEquals("Доц.", item.teacherPosition)
        assertEquals("ВИС11", item.groupName)
        assertEquals(17, parsed.data!!.info?.curWeekNumber)
        assertEquals("Верхняя неделя", parsed.data!!.info?.typesWeek?.firstOrNull()?.name)
    }
}
