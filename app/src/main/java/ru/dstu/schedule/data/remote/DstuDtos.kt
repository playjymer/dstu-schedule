package ru.dstu.schedule.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class YearsResponseDto(
    @SerialName("data") val data: YearsDataDto? = null,
    @SerialName("state") val state: Int? = null,
    @SerialName("msg") val message: String? = null
)

@Serializable
data class YearsDataDto(
    @SerialName("years") val years: List<String> = emptyList(),
    @SerialName("showPreviousYears") val showPreviousYears: Boolean? = null
)

@Serializable
data class GroupListResponseDto(
    @SerialName("data") val data: List<GroupDto> = emptyList(),
    @SerialName("state") val state: Int? = null,
    @SerialName("msg") val message: String? = null
)

@Serializable
data class GroupDto(
    @SerialName("name") val name: String = "",
    @SerialName("id") val id: Int = 0,
    @SerialName("kurs") val course: Int = 0,
    @SerialName("facul") val faculty: String = "",
    @SerialName("yearName") val yearName: String = "",
    @SerialName("facultyID") val facultyId: Int? = null
)

@Serializable
data class TeacherListResponseDto(
    @SerialName("data") val data: List<TeacherDto> = emptyList(),
    @SerialName("state") val state: Int? = null,
    @SerialName("msg") val message: String? = null
)

@Serializable
data class TeacherDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("kaf") val department: String? = null,
    @SerialName("idFromRasp") val idFromRasp: Boolean? = null
)

@Serializable
data class ScheduleResponseDto(
    @SerialName("data") val data: ScheduleDataDto? = null,
    @SerialName("state") val state: Int? = null,
    @SerialName("msg") val message: String? = null
)

@Serializable
data class ScheduleDataDto(
    @SerialName("isCyclicalSchedule") val isCyclicalSchedule: Boolean? = null,
    @SerialName("rasp") val rasp: List<LessonDto> = emptyList(),
    @SerialName("info") val info: ScheduleInfoDto? = null
)

@Serializable
data class ScheduleInfoDto(
    @SerialName("year") val year: String? = null,
    @SerialName("curWeekNumber") val curWeekNumber: Int? = null,
    @SerialName("curNumNed") val curNumNed: Int? = null,
    @SerialName("selectedNumNed") val selectedNumNed: Int? = null,
    @SerialName("curSem") val curSem: Int? = null,
    @SerialName("dateUploadingRasp") val dateUploadingRasp: String? = null,
    @SerialName("typesWeek") val typesWeek: List<WeekTypeDto> = emptyList()
)

@Serializable
data class WeekTypeDto(
    @SerialName("typeWeekID") val typeWeekId: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("shortName") val shortName: String = ""
)

@Serializable
data class LessonDto(
    @SerialName("код") val code: Long = 0L,
    @SerialName("дата") val date: String = "",
    @SerialName("датаНачала") val startDateTime: String = "",
    @SerialName("датаОкончания") val endDateTime: String = "",
    @SerialName("перерыв") val breakMinutes: Double? = null,
    @SerialName("начало") val startTime: String = "",
    @SerialName("конец") val endTime: String = "",
    @SerialName("деньНедели") val dayOfWeek: Int = 0,
    @SerialName("день_недели") val dayOfWeekName: String = "",
    @SerialName("типНедели") val weekType: Int = 0,
    @SerialName("номерПодгруппы") val subgroup: Int = 0,
    @SerialName("дисциплина") val discipline: String = "",
    @SerialName("преподаватель") val teacherFull: String? = null,
    @SerialName("фиоПреподавателя") val teacherShort: String? = null,
    @SerialName("кодПреподавателя") val teacherId: Int = 0,
    @SerialName("должность") val teacherPosition: String? = null,
    @SerialName("аудитория") val auditorium: String? = null,
    @SerialName("учебныйГод") val academicYear: String? = null,
    @SerialName("группа") val groupName: String? = null,
    @SerialName("номерЗанятия") val lessonNumber: Int = 0,
    @SerialName("замена") val isReplacement: Boolean = false,
    @SerialName("цвет") val colorHex: String? = null
)
