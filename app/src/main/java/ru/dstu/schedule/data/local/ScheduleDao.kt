package ru.dstu.schedule.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {

    @Query("SELECT * FROM groups ORDER BY name COLLATE NOCASE ASC")
    fun observeAllGroups(): Flow<List<GroupEntity>>

    @Query("SELECT COUNT(*) FROM groups")
    suspend fun getGroupCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<GroupEntity>)

    @Query("DELETE FROM groups")
    suspend fun deleteAllGroups()

    @Transaction
    suspend fun replaceGroups(groups: List<GroupEntity>) {
        deleteAllGroups()
        insertGroups(groups)
    }

    @Query("SELECT * FROM teachers ORDER BY name COLLATE NOCASE ASC")
    fun observeAllTeachers(): Flow<List<TeacherEntity>>

    @Query("SELECT COUNT(*) FROM teachers")
    suspend fun getTeacherCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeachers(teachers: List<TeacherEntity>)

    @Query("DELETE FROM teachers")
    suspend fun deleteAllTeachers()

    @Transaction
    suspend fun replaceTeachers(teachers: List<TeacherEntity>) {
        deleteAllTeachers()
        insertTeachers(teachers)
    }

    @Query("SELECT * FROM lessons WHERE ownerKey = :ownerKey ORDER BY startEpochMillis ASC, subgroup ASC, lessonNumber ASC")
    fun observeLessons(ownerKey: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE ownerKey = :ownerKey ORDER BY startEpochMillis ASC, subgroup ASC, lessonNumber ASC")
    suspend fun getLessonsSync(ownerKey: String): List<LessonEntity>

    @Query("SELECT COUNT(*) FROM lessons WHERE ownerKey = :ownerKey")
    suspend fun getLessonCount(ownerKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Query("DELETE FROM lessons WHERE ownerKey = :ownerKey")
    suspend fun deleteLessons(ownerKey: String)

    @Transaction
    suspend fun replaceLessons(ownerKey: String, lessons: List<LessonEntity>) {
        deleteLessons(ownerKey)
        insertLessons(lessons)
    }
}
