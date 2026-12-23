package ru.dstu.schedule.domain

import ru.dstu.schedule.data.local.LessonEntity
import java.time.LocalDate

enum class ChangeKind {
    ADDED,
    REMOVED,
    ROOM_CHANGED,
    TEACHER_CHANGED,
    REPLACED
}

data class ScheduleChange(
    val kind: ChangeKind,
    val dateIso: String,
    val startTime: String,
    val subject: String,
    val summaryLine: String
)

object ScheduleDiffEngine {

    private data class SlotKey(
        val dateIso: String,
        val startTime: String,
        val subgroup: Int
    )

    fun diff(
        oldLessons: List<LessonEntity>,
        newLessons: List<LessonEntity>,
        subgroupFilter: Int,
        today: LocalDate,
        horizonDays: Long = 14L
    ): List<ScheduleChange> {
        val maxDate = today.plusDays(horizonDays)

        val oldMap = indexRelevant(oldLessons, subgroupFilter, today, maxDate)
        val newMap = indexRelevant(newLessons, subgroupFilter, today, maxDate)

        val changes = mutableListOf<ScheduleChange>()
        val allKeys = (oldMap.keys + newMap.keys).sortedWith(
            compareBy<SlotKey>({ it.dateIso }, { it.startTime }, { it.subgroup })
        )

        for (key in allKeys) {
            val oldItem = oldMap[key]
            val newItem = newMap[key]
            val dateLabel = formatCompactDate(key.dateIso, today)

            when {
                oldItem == null && newItem != null -> {
                    val roomPart = if (newItem.auditorium.isNotBlank() && newItem.auditorium != "—") {
                        ", ${newItem.auditorium}"
                    } else {
                        ""
                    }
                    changes.add(
                        ScheduleChange(
                            kind = ChangeKind.ADDED,
                            dateIso = key.dateIso,
                            startTime = key.startTime,
                            subject = newItem.cleanSubject,
                            summaryLine = "Добавлена: ${newItem.cleanSubject} ($dateLabel, ${key.startTime}$roomPart)"
                        )
                    )
                }
                oldItem != null && newItem == null -> {
                    changes.add(
                        ScheduleChange(
                            kind = ChangeKind.REMOVED,
                            dateIso = key.dateIso,
                            startTime = key.startTime,
                            subject = oldItem.cleanSubject,
                            summaryLine = "Отменена: ${oldItem.cleanSubject} ($dateLabel, ${key.startTime})"
                        )
                    )
                }
                oldItem != null && newItem != null -> {
                    val subjectChanged = !oldItem.cleanSubject.equals(newItem.cleanSubject, ignoreCase = true)
                    val becameReplacement = !oldItem.isReplacement && newItem.isReplacement
                    val roomChanged = oldItem.auditorium.trim() != newItem.auditorium.trim()
                    val teacherChanged = oldItem.teacherShort.trim() != newItem.teacherShort.trim()

                    when {
                        subjectChanged || becameReplacement -> {
                            val roomPart = if (newItem.auditorium.isNotBlank() && newItem.auditorium != "—") {
                                " (${newItem.auditorium})"
                            } else {
                                ""
                            }
                            changes.add(
                                ScheduleChange(
                                    kind = ChangeKind.REPLACED,
                                    dateIso = key.dateIso,
                                    startTime = key.startTime,
                                    subject = newItem.cleanSubject,
                                    summaryLine = "Замена ($dateLabel, ${key.startTime}): ${newItem.cleanSubject}$roomPart"
                                )
                            )
                        }
                        roomChanged -> {
                            changes.add(
                                ScheduleChange(
                                    kind = ChangeKind.ROOM_CHANGED,
                                    dateIso = key.dateIso,
                                    startTime = key.startTime,
                                    subject = newItem.cleanSubject,
                                    summaryLine = "Аудитория ($dateLabel, ${key.startTime}): ${newItem.cleanSubject} — ${oldItem.auditorium} → ${newItem.auditorium}"
                                )
                            )
                        }
                        teacherChanged -> {
                            val teacherLabel = newItem.teacherShort.ifBlank { "не указан" }
                            changes.add(
                                ScheduleChange(
                                    kind = ChangeKind.TEACHER_CHANGED,
                                    dateIso = key.dateIso,
                                    startTime = key.startTime,
                                    subject = newItem.cleanSubject,
                                    summaryLine = "Преподаватель ($dateLabel, ${key.startTime}): ${newItem.cleanSubject} — $teacherLabel"
                                )
                            )
                        }
                    }
                }
            }
        }

        return changes
    }

    private fun indexRelevant(
        lessons: List<LessonEntity>,
        subgroupFilter: Int,
        today: LocalDate,
        maxDate: LocalDate
    ): Map<SlotKey, LessonEntity> {
        val result = LinkedHashMap<SlotKey, LessonEntity>()
        lessons.forEach { lesson ->
            val matchesSub = subgroupFilter == 0 || lesson.subgroup == 0 || lesson.subgroup == subgroupFilter
            if (!matchesSub) return@forEach
            val date = runCatching { LocalDate.parse(lesson.dateIso) }.getOrNull() ?: return@forEach
            if (date.isBefore(today) || date.isAfter(maxDate)) return@forEach
            val key = SlotKey(lesson.dateIso, lesson.startTime, lesson.subgroup)
            result[key] = lesson
        }
        return result
    }

    private fun formatCompactDate(dateIso: String, today: LocalDate): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
        return when (date) {
            today -> "сегодня"
            today.plusDays(1) -> "завтра"
            else -> ScheduleEngine.formatShortDateRu(date)
        }
    }
}
