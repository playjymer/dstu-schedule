package ru.dstu.schedule.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dstu_schedule_prefs")

data class UserPrefs(
    val selectedGroupId: Int? = null,
    val selectedGroupName: String = "",
    val selectedGroupFaculty: String = "",
    val selectedGroupCourse: Int = 0,
    val academicYear: String = "",
    val subgroupFilter: Int = 0,
    val showNextDuringCurrent: Boolean = false,
    val useDynamicColors: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val lastSyncedAtMillis: Long = 0L,
    val groupsLastSyncedAtMillis: Long = 0L,
    val teachersLastSyncedAtMillis: Long = 0L,
    val serverUploadedAt: String = "",
    val curWeekNumber: Int = 0,
    val curWeekTypeName: String = "",
    val pendingSync: Boolean = false,
    val lastSyncError: String? = null
) {
    val hasSelectedGroup: Boolean
        get() = selectedGroupId != null && selectedGroupId > 0 && selectedGroupName.isNotBlank()
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val GROUP_ID = intPreferencesKey("selected_group_id")
        val GROUP_NAME = stringPreferencesKey("selected_group_name")
        val GROUP_FACULTY = stringPreferencesKey("selected_group_faculty")
        val GROUP_COURSE = intPreferencesKey("selected_group_course")
        val ACADEMIC_YEAR = stringPreferencesKey("academic_year")
        val SUBGROUP_FILTER = intPreferencesKey("subgroup_filter")
        val SHOW_NEXT_DURING_CURRENT = booleanPreferencesKey("show_next_during_current")
        val USE_DYNAMIC_COLORS = booleanPreferencesKey("use_dynamic_colors")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at_millis")
        val GROUPS_LAST_SYNCED_AT = longPreferencesKey("groups_last_synced_at_millis")
        val TEACHERS_LAST_SYNCED_AT = longPreferencesKey("teachers_last_synced_at_millis")
        val SERVER_UPLOADED_AT = stringPreferencesKey("server_uploaded_at")
        val CUR_WEEK_NUMBER = intPreferencesKey("cur_week_number")
        val CUR_WEEK_TYPE_NAME = stringPreferencesKey("cur_week_type_name")
        val PENDING_SYNC = booleanPreferencesKey("pending_sync")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { mapPrefs(it) }

    suspend fun getPrefs(): UserPrefs = mapPrefs(context.dataStore.data.first())

    suspend fun saveSelectedGroup(group: GroupEntity) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GROUP_ID] = group.id
            prefs[Keys.GROUP_NAME] = group.name
            prefs[Keys.GROUP_FACULTY] = group.faculty
            prefs[Keys.GROUP_COURSE] = group.course
            prefs[Keys.ACADEMIC_YEAR] = group.yearName
            prefs[Keys.SUBGROUP_FILTER] = 0
            prefs[Keys.LAST_SYNCED_AT] = 0L
            prefs[Keys.SERVER_UPLOADED_AT] = ""
            prefs[Keys.PENDING_SYNC] = true
            prefs.remove(Keys.LAST_SYNC_ERROR)
        }
    }

    suspend fun updateSubgroupFilter(subgroup: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SUBGROUP_FILTER] = subgroup.coerceIn(0, 2)
        }
    }

    suspend fun updateShowNextDuringCurrent(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_NEXT_DURING_CURRENT] = enabled
        }
    }

    suspend fun updateUseDynamicColors(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_DYNAMIC_COLORS] = enabled
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun markGroupsSynced(year: String, syncedAtMillis: Long) {
        context.dataStore.edit { prefs ->
            if (year.isNotBlank()) prefs[Keys.ACADEMIC_YEAR] = year
            prefs[Keys.GROUPS_LAST_SYNCED_AT] = syncedAtMillis
        }
    }

    suspend fun markTeachersSynced(year: String, syncedAtMillis: Long) {
        context.dataStore.edit { prefs ->
            if (year.isNotBlank()) prefs[Keys.ACADEMIC_YEAR] = year
            prefs[Keys.TEACHERS_LAST_SYNCED_AT] = syncedAtMillis
        }
    }

    suspend fun markScheduleSynced(
        syncedAtMillis: Long,
        serverUploadedAt: String,
        curWeekNumber: Int,
        curWeekTypeName: String,
        academicYear: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_AT] = syncedAtMillis
            prefs[Keys.SERVER_UPLOADED_AT] = serverUploadedAt
            if (curWeekNumber > 0) prefs[Keys.CUR_WEEK_NUMBER] = curWeekNumber
            if (curWeekTypeName.isNotBlank()) prefs[Keys.CUR_WEEK_TYPE_NAME] = curWeekTypeName
            if (academicYear.isNotBlank()) prefs[Keys.ACADEMIC_YEAR] = academicYear
            prefs[Keys.PENDING_SYNC] = false
            prefs.remove(Keys.LAST_SYNC_ERROR)
        }
    }

    suspend fun markSyncFailed(errorMessage: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PENDING_SYNC] = true
            prefs[Keys.LAST_SYNC_ERROR] = errorMessage
        }
    }

    private fun mapPrefs(p: Preferences): UserPrefs = UserPrefs(
        selectedGroupId = p[Keys.GROUP_ID],
        selectedGroupName = p[Keys.GROUP_NAME].orEmpty(),
        selectedGroupFaculty = p[Keys.GROUP_FACULTY].orEmpty(),
        selectedGroupCourse = p[Keys.GROUP_COURSE] ?: 0,
        academicYear = p[Keys.ACADEMIC_YEAR].orEmpty(),
        subgroupFilter = p[Keys.SUBGROUP_FILTER] ?: 0,
        showNextDuringCurrent = p[Keys.SHOW_NEXT_DURING_CURRENT] ?: false,
        useDynamicColors = p[Keys.USE_DYNAMIC_COLORS] ?: false,
        notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: true,
        lastSyncedAtMillis = p[Keys.LAST_SYNCED_AT] ?: 0L,
        groupsLastSyncedAtMillis = p[Keys.GROUPS_LAST_SYNCED_AT] ?: 0L,
        teachersLastSyncedAtMillis = p[Keys.TEACHERS_LAST_SYNCED_AT] ?: 0L,
        serverUploadedAt = p[Keys.SERVER_UPLOADED_AT].orEmpty(),
        curWeekNumber = p[Keys.CUR_WEEK_NUMBER] ?: 0,
        curWeekTypeName = p[Keys.CUR_WEEK_TYPE_NAME].orEmpty(),
        pendingSync = p[Keys.PENDING_SYNC] ?: false,
        lastSyncError = p[Keys.LAST_SYNC_ERROR]
    )
}
