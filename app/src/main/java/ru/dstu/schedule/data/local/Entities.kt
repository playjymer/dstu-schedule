package ru.dstu.schedule.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "groups",
    indices = [
        Index(value = ["searchKey"]),
        Index(value = ["course"])
    ]
)
data class GroupEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val course: Int,
    val faculty: String,
    val yearName: String,
    val searchKey: String
)

@Entity(
    tableName = "lessons",
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["groupId", "startEpochMillis"]),
        Index(value = ["groupId", "dateIso"])
    ]
)
data class LessonEntity(
    @PrimaryKey val uniqueKey: String,
    val code: Long,
    val groupId: Int,
    val dateIso: String,
    val startIso: String,
    val endIso: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val startTime: String,
    val endTime: String,
    val lessonNumber: Int,
    val subgroup: Int,
    val rawDiscipline: String,
    val cleanSubject: String,
    val lessonType: String,
    val teacherShort: String,
    val teacherFull: String,
    val auditorium: String,
    val isReplacement: Boolean,
    val weekType: Int
)
