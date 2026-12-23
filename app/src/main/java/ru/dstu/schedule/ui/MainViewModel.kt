package ru.dstu.schedule.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.dstu.schedule.DstuScheduleApp
import ru.dstu.schedule.data.SyncResult
import ru.dstu.schedule.data.local.GroupEntity
import ru.dstu.schedule.data.local.LessonEntity
import ru.dstu.schedule.data.local.ScheduleOwnerKey
import ru.dstu.schedule.data.local.TeacherEntity
import ru.dstu.schedule.data.local.UserPrefs
import ru.dstu.schedule.domain.LessonSlot
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.domain.UpcomingScheduleSnapshot
import java.time.LocalDate

enum class ExploreMode {
    TEACHERS,
    GROUPS
}

sealed class InspectedTarget {
    abstract val ownerKey: String

    data class TeacherTarget(
        val id: Int,
        val name: String,
        val department: String = ""
    ) : InspectedTarget() {
        override val ownerKey: String get() = ScheduleOwnerKey.teacher(id)
    }

    data class GroupTarget(
        val group: GroupEntity
    ) : InspectedTarget() {
        override val ownerKey: String get() = ScheduleOwnerKey.group(group.id)
    }
}

data class MainUiState(
    val prefs: UserPrefs = UserPrefs(),
    val isPrefsLoaded: Boolean = false,
    val allGroups: List<GroupEntity> = emptyList(),
    val filteredGroups: List<GroupEntity> = emptyList(),
    val allTeachers: List<TeacherEntity> = emptyList(),
    val filteredTeachers: List<TeacherEntity> = emptyList(),
    val exploreMode: ExploreMode = ExploreMode.TEACHERS,
    val exploreQuery: String = "",
    val exploreCourseFilter: Int = 0,
    val exploreFilteredGroups: List<GroupEntity> = emptyList(),
    val inspectedTarget: InspectedTarget? = null,
    val inspectedLessons: List<LessonEntity> = emptyList(),
    val inspectedDate: LocalDate = LocalDate.now(ScheduleEngine.MOSCOW_ZONE),
    val isExploreSyncing: Boolean = false,
    val exploreSyncError: String? = null,
    val lessons: List<LessonEntity> = emptyList(),
    val searchQuery: String = "",
    val courseFilter: Int = 0,
    val selectedDate: LocalDate = LocalDate.now(ScheduleEngine.MOSCOW_ZONE),
    val weekDays: List<LocalDate> = ScheduleEngine.weekDaysOf(LocalDate.now(ScheduleEngine.MOSCOW_ZONE)),
    val daySlots: List<LessonSlot> = emptyList(),
    val lessonDays: Set<LocalDate> = emptySet(),
    val snapshot: UpcomingScheduleSnapshot = ScheduleEngine.calculate(emptyList(), 0, false),
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val isGroupsLoading: Boolean = false,
    val groupsError: String? = null,
    val isTeachersLoading: Boolean = false,
    val teachersError: String? = null,
    val snackbarMessage: String? = null,
    val nowMillis: Long = System.currentTimeMillis()
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DstuScheduleApp
    private val repository = app.container.repository
    private val connectivity = app.container.connectivityMonitor

    private val searchQueryFlow = MutableStateFlow("")
    private val courseFilterFlow = MutableStateFlow(0)
    private val selectedDateFlow = MutableStateFlow(LocalDate.now(ScheduleEngine.MOSCOW_ZONE))
    private val isGroupsLoadingFlow = MutableStateFlow(false)
    private val groupsErrorFlow = MutableStateFlow<String?>(null)
    private val isTeachersLoadingFlow = MutableStateFlow(false)
    private val teachersErrorFlow = MutableStateFlow<String?>(null)
    private val snackbarMessageFlow = MutableStateFlow<String?>(null)

    private val exploreModeFlow = MutableStateFlow(ExploreMode.TEACHERS)
    private val exploreQueryFlow = MutableStateFlow("")
    private val exploreCourseFilterFlow = MutableStateFlow(0)
    private val inspectedTargetFlow = MutableStateFlow<InspectedTarget?>(null)
    private val inspectedDateFlow = MutableStateFlow(LocalDate.now(ScheduleEngine.MOSCOW_ZONE))
    private val isExploreSyncingFlow = MutableStateFlow(false)
    private val exploreSyncErrorFlow = MutableStateFlow<String?>(null)

    private val _prefsLoaded = MutableStateFlow(false)

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }

    private val lessonsFlow: StateFlow<List<LessonEntity>> = repository.prefsFlow
        .map { it.selectedGroupId }
        .distinctUntilChanged()
        .flatMapLatest { groupId ->
            if (groupId != null && groupId > 0) {
                repository.observeLessons(ScheduleOwnerKey.group(groupId))
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val inspectedLessonsFlow: StateFlow<List<LessonEntity>> = inspectedTargetFlow
        .flatMapLatest { target ->
            if (target != null) {
                repository.observeLessons(target.ownerKey)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val primaryDataFlow = combine(
        repository.prefsFlow,
        repository.observeAllGroups(),
        repository.observeAllTeachers(),
        lessonsFlow,
        connectivity.isOnline
    ) { prefs, groups, teachers, lessons, isOnline ->
        _prefsLoaded.value = true
        PrimaryBundle(prefs, groups, teachers, lessons, isOnline)
    }

    private val syncFlagsFlow = combine(
        repository.isSyncing,
        isGroupsLoadingFlow,
        groupsErrorFlow,
        isTeachersLoadingFlow,
        teachersErrorFlow
    ) { isSyncing, groupsLoading, groupsError, teachersLoading, teachersError ->
        SyncFlagsBundle(isSyncing, groupsLoading, groupsError, teachersLoading, teachersError)
    }

    private val pickerControlsFlow = combine(
        searchQueryFlow,
        courseFilterFlow,
        selectedDateFlow,
        tickerFlow,
        snackbarMessageFlow
    ) { query, course, date, nowMillis, snackbar ->
        PickerControlsBundle(query, course, date, nowMillis, snackbar)
    }

    private val exploreBundleFlow = combine(
        combine(exploreModeFlow, exploreQueryFlow, exploreCourseFilterFlow) { m, q, c -> Triple(m, q, c) },
        combine(inspectedTargetFlow, inspectedLessonsFlow, inspectedDateFlow) { t, l, d -> Triple(t, l, d) },
        combine(isExploreSyncingFlow, exploreSyncErrorFlow) { s, e -> s to e }
    ) { modeQueryCourse, targetLessonsDate, syncPair ->
        ExploreBundle(
            mode = modeQueryCourse.first,
            query = modeQueryCourse.second,
            courseFilter = modeQueryCourse.third,
            inspectedTarget = targetLessonsDate.first,
            inspectedLessons = targetLessonsDate.second,
            inspectedDate = targetLessonsDate.third,
            isExploreSyncing = syncPair.first,
            exploreSyncError = syncPair.second
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        primaryDataFlow,
        syncFlagsFlow,
        pickerControlsFlow,
        exploreBundleFlow
    ) { primary, flags, picker, explore ->
        val trimmedPickerQuery = picker.query.trim().lowercase()
        val pickerFilteredGroups = primary.groups.filter { group ->
            val matchesCourse = when (picker.course) {
                0 -> true
                5 -> group.course >= 5
                else -> group.course == picker.course
            }
            val matchesQuery = trimmedPickerQuery.isEmpty() || group.searchKey.contains(trimmedPickerQuery)
            matchesCourse && matchesQuery
        }

        val trimmedExploreQuery = explore.query.trim().lowercase()
        val exploreFilteredGroups = primary.groups.filter { group ->
            val matchesCourse = when (explore.courseFilter) {
                0 -> true
                5 -> group.course >= 5
                else -> group.course == explore.courseFilter
            }
            val matchesQuery = trimmedExploreQuery.isEmpty() || group.searchKey.contains(trimmedExploreQuery)
            matchesCourse && matchesQuery
        }
        val filteredTeachers = primary.teachers.filter { teacher ->
            trimmedExploreQuery.isEmpty() || teacher.searchKey.contains(trimmedExploreQuery)
        }

        val snapshot = ScheduleEngine.calculate(
            lessons = primary.lessons,
            subgroupFilter = primary.prefs.subgroupFilter,
            showNextDuringCurrent = primary.prefs.showNextDuringCurrent,
            nowMillis = picker.nowMillis
        )

        val daySlots = ScheduleEngine.groupDaySlots(
            lessons = primary.lessons,
            subgroupFilter = primary.prefs.subgroupFilter,
            date = picker.date
        )

        val lessonDays = ScheduleEngine.lessonDaysInSet(primary.lessons, primary.prefs.subgroupFilter)
        val weekDays = ScheduleEngine.weekDaysOf(picker.date)

        MainUiState(
            prefs = primary.prefs,
            isPrefsLoaded = _prefsLoaded.value,
            allGroups = primary.groups,
            filteredGroups = pickerFilteredGroups,
            allTeachers = primary.teachers,
            filteredTeachers = filteredTeachers,
            exploreMode = explore.mode,
            exploreQuery = explore.query,
            exploreCourseFilter = explore.courseFilter,
            exploreFilteredGroups = exploreFilteredGroups,
            inspectedTarget = explore.inspectedTarget,
            inspectedLessons = explore.inspectedLessons,
            inspectedDate = explore.inspectedDate,
            isExploreSyncing = explore.isExploreSyncing,
            exploreSyncError = explore.exploreSyncError,
            lessons = primary.lessons,
            searchQuery = picker.query,
            courseFilter = picker.course,
            selectedDate = picker.date,
            weekDays = weekDays,
            daySlots = daySlots,
            lessonDays = lessonDays,
            snapshot = snapshot,
            isOnline = primary.isOnline,
            isSyncing = flags.isSyncing,
            isGroupsLoading = flags.groupsLoading,
            groupsError = flags.groupsError,
            isTeachersLoading = flags.teachersLoading,
            teachersError = flags.teachersError,
            snackbarMessage = picker.snackbar,
            nowMillis = picker.nowMillis
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    val snackbarMessage: StateFlow<String?> = snackbarMessageFlow.asStateFlow()

    init {
        viewModelScope.launch {
            refreshGroups(force = false)
        }
        viewModelScope.launch {
            refreshTeachers(force = false)
        }
        viewModelScope.launch {
            val prefs = repository.preferences.getPrefs()
            if (prefs.hasSelectedGroup) {
                repository.syncSelectedGroup(force = false)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setCourseFilter(course: Int) {
        courseFilterFlow.value = course
    }

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
    }

    fun shiftWeek(deltaWeeks: Long) {
        selectedDateFlow.value = selectedDateFlow.value.plusWeeks(deltaWeeks)
    }

    fun jumpToToday() {
        selectedDateFlow.value = LocalDate.now(ScheduleEngine.MOSCOW_ZONE)
    }

    fun setExploreMode(mode: ExploreMode) {
        exploreModeFlow.value = mode
        if (mode == ExploreMode.TEACHERS && uiState.value.allTeachers.isEmpty()) {
            refreshTeachers(force = false)
        } else if (mode == ExploreMode.GROUPS && uiState.value.allGroups.isEmpty()) {
            refreshGroups(force = false)
        }
    }

    fun updateExploreQuery(query: String) {
        exploreQueryFlow.value = query
    }

    fun setExploreCourseFilter(course: Int) {
        exploreCourseFilterFlow.value = course
    }

    fun refreshExploreDirectory() {
        if (exploreModeFlow.value == ExploreMode.TEACHERS) {
            refreshTeachers(force = true)
        } else {
            refreshGroups(force = true)
        }
    }

    fun openTeacherSchedule(teacherId: Int, name: String, department: String = "") {
        val resolvedDept = department.ifBlank {
            uiState.value.allTeachers.firstOrNull { it.id == teacherId }?.department.orEmpty()
        }
        val target = InspectedTarget.TeacherTarget(teacherId, name, resolvedDept)
        inspectedTargetFlow.value = target
        inspectedDateFlow.value = LocalDate.now(ScheduleEngine.MOSCOW_ZONE)
        refreshInspectedSchedule()
    }

    fun openOtherGroupSchedule(group: GroupEntity) {
        inspectedTargetFlow.value = InspectedTarget.GroupTarget(group)
        inspectedDateFlow.value = LocalDate.now(ScheduleEngine.MOSCOW_ZONE)
        refreshInspectedSchedule()
    }

    fun closeInspectedSchedule() {
        inspectedTargetFlow.value = null
        exploreSyncErrorFlow.value = null
    }

    fun selectInspectedDate(date: LocalDate) {
        inspectedDateFlow.value = date
    }

    fun shiftInspectedWeek(deltaWeeks: Long) {
        inspectedDateFlow.value = inspectedDateFlow.value.plusWeeks(deltaWeeks)
    }

    fun jumpInspectedToToday() {
        inspectedDateFlow.value = LocalDate.now(ScheduleEngine.MOSCOW_ZONE)
    }

    fun refreshInspectedSchedule() {
        val target = inspectedTargetFlow.value ?: return
        viewModelScope.launch {
            isExploreSyncingFlow.value = true
            exploreSyncErrorFlow.value = null
            val result = when (target) {
                is InspectedTarget.TeacherTarget -> repository.syncTeacher(target.id)
                is InspectedTarget.GroupTarget -> repository.syncOtherGroup(target.group.id)
            }
            if (result is SyncResult.Error) {
                exploreSyncErrorFlow.value = result.message
            }
            isExploreSyncingFlow.value = false
        }
    }

    fun refreshGroups(force: Boolean) {
        if (isGroupsLoadingFlow.value) return
        viewModelScope.launch {
            isGroupsLoadingFlow.value = true
            groupsErrorFlow.value = null
            when (val result = repository.refreshGroups(force = force)) {
                is SyncResult.Error -> groupsErrorFlow.value = result.message
                is SyncResult.Success, SyncResult.Skipped -> groupsErrorFlow.value = null
            }
            isGroupsLoadingFlow.value = false
        }
    }

    fun refreshTeachers(force: Boolean) {
        if (isTeachersLoadingFlow.value) return
        viewModelScope.launch {
            isTeachersLoadingFlow.value = true
            teachersErrorFlow.value = null
            when (val result = repository.refreshTeachers(force = force)) {
                is SyncResult.Error -> teachersErrorFlow.value = result.message
                is SyncResult.Success, SyncResult.Skipped -> teachersErrorFlow.value = null
            }
            isTeachersLoadingFlow.value = false
        }
    }

    fun selectGroup(group: GroupEntity, onComplete: () -> Unit) {
        viewModelScope.launch {
            val result = repository.selectGroup(group)
            onComplete()
            when (result) {
                is SyncResult.Success -> {
                    snackbarMessageFlow.value = if (result.count > 0) {
                        "Группа ${group.name} сохранена, загружено пар: ${result.count}"
                    } else {
                        "Группа ${group.name} сохранена"
                    }
                }
                is SyncResult.Error -> {
                    snackbarMessageFlow.value = "Группа ${group.name} сохранена. ${result.message}"
                }
                SyncResult.Skipped -> Unit
            }
        }
    }

    fun refreshScheduleNow() {
        viewModelScope.launch {
            when (val result = repository.syncSelectedGroup(force = true)) {
                is SyncResult.Success -> {
                    snackbarMessageFlow.value = if (result.changesCount > 0) {
                        "Расписание обновлено, изменений: ${result.changesCount}"
                    } else {
                        "Расписание обновлено"
                    }
                }
                is SyncResult.Error -> {
                    snackbarMessageFlow.value = "${result.message}. Показан кэш"
                }
                SyncResult.Skipped -> Unit
            }
        }
    }

    fun setSubgroupFilter(subgroup: Int) {
        viewModelScope.launch { repository.setSubgroupFilter(subgroup) }
    }

    fun setShowNextDuringCurrent(enabled: Boolean) {
        viewModelScope.launch { repository.setShowNextDuringCurrent(enabled) }
    }

    fun setUseDynamicColors(enabled: Boolean) {
        viewModelScope.launch { repository.setUseDynamicColors(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun showMessage(message: String) {
        snackbarMessageFlow.value = message
    }

    fun clearMessage() {
        snackbarMessageFlow.value = null
    }

    private data class PrimaryBundle(
        val prefs: UserPrefs,
        val groups: List<GroupEntity>,
        val teachers: List<TeacherEntity>,
        val lessons: List<LessonEntity>,
        val isOnline: Boolean
    )

    private data class SyncFlagsBundle(
        val isSyncing: Boolean,
        val groupsLoading: Boolean,
        val groupsError: String?,
        val teachersLoading: Boolean,
        val teachersError: String?
    )

    private data class PickerControlsBundle(
        val query: String,
        val course: Int,
        val date: LocalDate,
        val nowMillis: Long,
        val snackbar: String?
    )

    private data class ExploreBundle(
        val mode: ExploreMode,
        val query: String,
        val courseFilter: Int,
        val inspectedTarget: InspectedTarget?,
        val inspectedLessons: List<LessonEntity>,
        val inspectedDate: LocalDate,
        val isExploreSyncing: Boolean,
        val exploreSyncError: String?
    )
}
