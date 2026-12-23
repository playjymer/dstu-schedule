package ru.dstu.schedule.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.dstu.schedule.data.local.AppDatabase
import ru.dstu.schedule.data.local.GroupEntity
import ru.dstu.schedule.data.local.LessonEntity
import ru.dstu.schedule.data.local.ScheduleOwnerKey
import ru.dstu.schedule.data.local.TeacherEntity
import ru.dstu.schedule.data.local.UserPreferencesRepository
import ru.dstu.schedule.data.local.UserPrefs
import ru.dstu.schedule.data.remote.DstuApiClient
import ru.dstu.schedule.data.remote.LessonDto
import ru.dstu.schedule.data.remote.ScheduleInfoDto
import ru.dstu.schedule.domain.LessonParser
import ru.dstu.schedule.domain.ScheduleDiffEngine
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.notify.ScheduleNotifier
import ru.dstu.schedule.widget.WidgetUpdater
import ru.dstu.schedule.worker.SyncScheduleWorker
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

sealed class SyncResult {
    data class Success(val count: Int, val changesCount: Int = 0) : SyncResult()
    data class Error(val message: String) : SyncResult()
    data object Skipped : SyncResult()
}

class ScheduleRepository(
    private val context: Context,
    private val database: AppDatabase,
    val preferences: UserPreferencesRepository,
    private val apiClient: DstuApiClient
) {
    private val dao = database.scheduleDao()
    private val scheduleMutex = Mutex()
    private val groupsMutex = Mutex()
    private val teachersMutex = Mutex()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val prefsFlow: Flow<UserPrefs> = preferences.prefsFlow

    fun observeAllGroups(): Flow<List<GroupEntity>> = dao.observeAllGroups()

    fun observeAllTeachers(): Flow<List<TeacherEntity>> = dao.observeAllTeachers()

    fun observeLessons(ownerKey: String): Flow<List<LessonEntity>> =
        dao.observeLessons(ownerKey)

    suspend fun getLessonsSync(ownerKey: String): List<LessonEntity> =
        dao.getLessonsSync(ownerKey)

    suspend fun refreshGroups(force: Boolean = false): SyncResult = groupsMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val prefs = preferences.getPrefs()
                val now = System.currentTimeMillis()
                val cachedCount = dao.getGroupCount()
                if (!force && cachedCount > 0 && now - prefs.groupsLastSyncedAtMillis < DIRECTORY_TTL_MS) {
                    return@withContext SyncResult.Skipped
                }

                val year = apiClient.resolveCurrentAcademicYear()
                val remoteGroups = apiClient.fetchGroups(year)
                if (remoteGroups.isEmpty()) {
                    throw IOException("Сервер ДГТУ вернул пустой список групп")
                }

                val entities = remoteGroups
                    .distinctBy { it.id }
                    .map { dto ->
                        GroupEntity(
                            id = dto.id,
                            name = dto.name.trim(),
                            course = dto.course,
                            faculty = dto.faculty.trim(),
                            yearName = dto.yearName.ifBlank { year },
                            searchKey = "${dto.name} ${dto.faculty}".lowercase()
                        )
                    }
                    .sortedBy { it.name.lowercase() }

                dao.replaceGroups(entities)
                preferences.markGroupsSynced(year, now)
                SyncResult.Success(entities.size)
            } catch (e: Exception) {
                SyncResult.Error(friendlyError(e))
            }
        }
    }

    suspend fun refreshTeachers(force: Boolean = false): SyncResult = teachersMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val prefs = preferences.getPrefs()
                val now = System.currentTimeMillis()
                val cachedCount = dao.getTeacherCount()
                if (!force && cachedCount > 0 && now - prefs.teachersLastSyncedAtMillis < DIRECTORY_TTL_MS) {
                    return@withContext SyncResult.Skipped
                }

                val year = apiClient.resolveCurrentAcademicYear()
                val remoteTeachers = apiClient.fetchTeachers(year)
                if (remoteTeachers.isEmpty()) {
                    throw IOException("Сервер ДГТУ вернул пустой список преподавателей")
                }

                val entities = remoteTeachers
                    .distinctBy { it.id }
                    .map { dto ->
                        val cleanName = dto.name.trim()
                        val dept = dto.department?.trim().orEmpty()
                        TeacherEntity(
                            id = dto.id,
                            name = cleanName,
                            department = dept,
                            yearName = year,
                            searchKey = "$cleanName $dept".lowercase()
                        )
                    }
                    .sortedBy { it.name.lowercase() }

                dao.replaceTeachers(entities)
                preferences.markTeachersSynced(year, now)
                SyncResult.Success(entities.size)
            } catch (e: Exception) {
                SyncResult.Error(friendlyError(e))
            }
        }
    }

    suspend fun selectGroup(group: GroupEntity): SyncResult {
        preferences.saveSelectedGroup(group)
        val result = syncSelectedGroup(force = true)
        WidgetUpdater.updateAllWidgets(context)
        return result
    }

    suspend fun setSubgroupFilter(subgroup: Int) {
        preferences.updateSubgroupFilter(subgroup)
        WidgetUpdater.updateAllWidgets(context)
    }

    suspend fun setShowNextDuringCurrent(enabled: Boolean) {
        preferences.updateShowNextDuringCurrent(enabled)
        WidgetUpdater.updateAllWidgets(context)
    }

    suspend fun setUseDynamicColors(enabled: Boolean) {
        preferences.updateUseDynamicColors(enabled)
        WidgetUpdater.updateAllWidgets(context)
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        preferences.updateNotificationsEnabled(enabled)
    }

    suspend fun syncOtherGroup(groupId: Int): SyncResult = withContext(Dispatchers.IO) {
        val ownerKey = ScheduleOwnerKey.group(groupId)
        try {
            val today = LocalDate.now(ScheduleEngine.MOSCOW_ZONE)
            val (entities, _) = fetchAndMergeSchedule(ownerKey, today) { sdate ->
                apiClient.fetchSchedule(groupId = groupId, sdate = sdate)
            }
            val existingCount = dao.getLessonCount(ownerKey)
            if (entities.isNotEmpty() || existingCount == 0) {
                dao.replaceLessons(ownerKey, entities)
            }
            SyncResult.Success(entities.size)
        } catch (e: Exception) {
            SyncResult.Error(friendlyError(e))
        }
    }

    suspend fun syncTeacher(teacherId: Int): SyncResult = withContext(Dispatchers.IO) {
        val ownerKey = ScheduleOwnerKey.teacher(teacherId)
        try {
            val today = LocalDate.now(ScheduleEngine.MOSCOW_ZONE)
            val (entities, _) = fetchAndMergeSchedule(ownerKey, today) { sdate ->
                apiClient.fetchTeacherSchedule(teacherId = teacherId, sdate = sdate)
            }
            val existingCount = dao.getLessonCount(ownerKey)
            if (entities.isNotEmpty() || existingCount == 0) {
                dao.replaceLessons(ownerKey, entities)
            }
            SyncResult.Success(entities.size)
        } catch (e: Exception) {
            SyncResult.Error(friendlyError(e))
        }
    }

    suspend fun syncSelectedGroup(force: Boolean = false): SyncResult = scheduleMutex.withLock {
        withContext(Dispatchers.IO) {
            val prefs = preferences.getPrefs()
            val groupId = prefs.selectedGroupId ?: return@withContext SyncResult.Skipped
            val ownerKey = ScheduleOwnerKey.group(groupId)
            val now = System.currentTimeMillis()

            if (!force &&
                !prefs.pendingSync &&
                dao.getLessonCount(ownerKey) > 0 &&
                now - prefs.lastSyncedAtMillis < SCHEDULE_TTL_MS
            ) {
                return@withContext SyncResult.Skipped
            }

            _isSyncing.value = true
            try {
                val today = LocalDate.now(ScheduleEngine.MOSCOW_ZONE)
                val previousLessons = dao.getLessonsSync(ownerKey)

                val (entities, effectiveInfo) = fetchAndMergeSchedule(ownerKey, today) { sdate ->
                    apiClient.fetchSchedule(groupId = groupId, sdate = sdate)
                }

                // Guard: do not wipe valid cached data if server unexpectedly responds empty while we already had data.
                var changesCount = 0
                if (entities.isNotEmpty() || previousLessons.isEmpty()) {
                    if (prefs.notificationsEnabled &&
                        prefs.lastSyncedAtMillis > 0L &&
                        previousLessons.isNotEmpty() &&
                        entities.isNotEmpty()
                    ) {
                        val changes = ScheduleDiffEngine.diff(
                            oldLessons = previousLessons,
                            newLessons = entities,
                            subgroupFilter = prefs.subgroupFilter,
                            today = today
                        )
                        changesCount = changes.size
                        if (changes.isNotEmpty()) {
                            ScheduleNotifier.notifyChanges(context, prefs.selectedGroupName, changes)
                        }
                    }
                    dao.replaceLessons(ownerKey, entities)
                }

                val weekTypeName = resolveWeekTypeName(effectiveInfo)
                preferences.markScheduleSynced(
                    syncedAtMillis = System.currentTimeMillis(),
                    serverUploadedAt = effectiveInfo?.dateUploadingRasp.orEmpty(),
                    curWeekNumber = effectiveInfo?.curWeekNumber ?: 0,
                    curWeekTypeName = weekTypeName,
                    academicYear = effectiveInfo?.year.orEmpty()
                )

                WidgetUpdater.updateAllWidgets(context)
                SyncResult.Success(entities.size, changesCount)
            } catch (e: Exception) {
                val msg = friendlyError(e)
                preferences.markSyncFailed(msg)
                SyncScheduleWorker.enqueueWhenConnected(context)
                WidgetUpdater.updateAllWidgets(context)
                SyncResult.Error(msg)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private suspend fun fetchAndMergeSchedule(
        ownerKey: String,
        today: LocalDate,
        fetcher: suspend (LocalDate?) -> ru.dstu.schedule.data.remote.ScheduleDataDto
    ): Pair<List<LessonEntity>, ScheduleInfoDto?> {
        val fullData = fetcher(null)
        val mergedMap = LinkedHashMap<String, LessonEntity>()
        mapLessons(ownerKey, fullData.rasp).forEach { mergedMap[it.uniqueKey] = it }

        val latestDate = mergedMap.values.maxOfOrNull { it.dateIso }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        var effectiveInfo = fullData.info
        if (mergedMap.isEmpty() || (latestDate != null && latestDate.isBefore(today))) {
            val week1 = runCatching { fetcher(today) }.getOrNull()
            if (week1 != null) {
                mapLessons(ownerKey, week1.rasp).forEach { mergedMap[it.uniqueKey] = it }
                if (effectiveInfo == null || effectiveInfo.curWeekNumber == null) {
                    effectiveInfo = week1.info
                }
            }
            val week2 = runCatching { fetcher(today.plusDays(7)) }.getOrNull()
            if (week2 != null) {
                mapLessons(ownerKey, week2.rasp).forEach { mergedMap[it.uniqueKey] = it }
            }
        }

        val sorted = mergedMap.values.sortedWith(
            compareBy<LessonEntity>({ it.startEpochMillis }, { it.subgroup }, { it.lessonNumber }, { it.groupName })
        )
        return sorted to effectiveInfo
    }

    private fun resolveWeekTypeName(info: ScheduleInfoDto?): String {
        if (info == null) return ""
        val num = info.curNumNed ?: return ""
        return info.typesWeek.firstOrNull { it.typeWeekId == num }?.name.orEmpty()
    }

    private fun mapLessons(ownerKey: String, dtos: List<LessonDto>): List<LessonEntity> {
        return dtos.mapNotNull { dto ->
            val startLdt = parseLocalDateTime(dto.startDateTime) ?: return@mapNotNull null
            val endLdt = parseLocalDateTime(dto.endDateTime) ?: startLdt.plusMinutes(95)
            val zone = ScheduleEngine.MOSCOW_ZONE
            val startMillis = startLdt.atZone(zone).toInstant().toEpochMilli()
            val endMillis = endLdt.atZone(zone).toInstant().toEpochMilli()
            val dateIso = startLdt.toLocalDate().toString()
            val startTime = dto.startTime.ifBlank { formatHm(startLdt) }
            val endTime = dto.endTime.ifBlank { formatHm(endLdt) }
            val parsed = LessonParser.parse(dto.discipline, dto.colorHex)
            val groupLabel = dto.groupName?.trim().orEmpty()
            val key = "${ownerKey}_${dto.code}_${startLdt}_${dto.subgroup}_$groupLabel"

            LessonEntity(
                uniqueKey = key,
                code = dto.code,
                ownerKey = ownerKey,
                groupName = groupLabel,
                teacherId = dto.teacherId,
                teacherPosition = dto.teacherPosition?.trim().orEmpty(),
                dateIso = dateIso,
                startIso = dto.startDateTime.ifBlank { startLdt.toString() },
                endIso = dto.endDateTime.ifBlank { endLdt.toString() },
                startEpochMillis = startMillis,
                endEpochMillis = endMillis,
                startTime = startTime,
                endTime = endTime,
                lessonNumber = dto.lessonNumber,
                subgroup = dto.subgroup,
                rawDiscipline = dto.discipline.trim(),
                cleanSubject = parsed.subject,
                lessonType = parsed.type.name,
                teacherShort = LessonParser.formatTeacher(dto.teacherShort, dto.teacherFull),
                teacherFull = dto.teacherFull?.trim().orEmpty(),
                auditorium = LessonParser.formatAuditorium(dto.auditorium),
                isReplacement = dto.isReplacement,
                weekType = dto.weekType
            )
        }
    }

    private fun parseLocalDateTime(raw: String): LocalDateTime? {
        if (raw.isBlank()) return null
        val cleaned = raw.trim().substringBefore('+')
        return runCatching { LocalDateTime.parse(cleaned, DateTimeFormatter.ISO_LOCAL_DATE_TIME) }.getOrNull()
    }

    private fun formatHm(dt: LocalDateTime): String =
        "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"

    private fun friendlyError(error: Throwable): String {
        return when (error) {
            is java.net.UnknownHostException -> "Нет подключения к интернету"
            is java.net.SocketTimeoutException -> "Сервер ДГТУ не ответил вовремя"
            is javax.net.ssl.SSLException -> "Ошибка защищённого соединения с ДГТУ"
            is IOException -> error.message ?: "Не удалось загрузить расписание"
            else -> "Ошибка обработки данных расписания"
        }
    }

    companion object {
        const val SCHEDULE_TTL_MS = 30 * 60 * 1000L // 30 min
        const val DIRECTORY_TTL_MS = 7L * 24 * 60 * 60 * 1000L // 7 days
    }
}
