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

    @Query("SELECT * FROM lessons WHERE groupId = :groupId ORDER BY startEpochMillis ASC, subgroup ASC, lessonNumber ASC")
    fun observeLessonsForGroup(groupId: Int): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE groupId = :groupId ORDER BY startEpochMillis ASC, subgroup ASC, lessonNumber ASC")
    suspend fun getLessonsForGroupSync(groupId: Int): List<LessonEntity>

    @Query("SELECT COUNT(*) FROM lessons WHERE groupId = :groupId")
    suspend fun getLessonCountForGroup(groupId: Int): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Query("DELETE FROM lessons WHERE groupId = :groupId")
    suspend fun deleteLessonsForGroup(groupId: Int)

    @Transaction
    suspend fun replaceLessonsForGroup(groupId: Int, lessons: List<LessonEntity>) {
        deleteLessonsForGroup(groupId)
        insertLessons(lessons)
    }
}
