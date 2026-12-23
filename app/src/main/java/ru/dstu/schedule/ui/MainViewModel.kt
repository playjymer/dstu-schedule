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
import ru.dstu.schedule.data.local.UserPrefs
import ru.dstu.schedule.domain.LessonSlot
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.domain.UpcomingScheduleSnapshot
import java.time.LocalDate

data class MainUiState(
    val prefs: UserPrefs = UserPrefs(),
    val isPrefsLoaded: Boolean = false,
    val allGroups: List<GroupEntity> = emptyList(),
    val filteredGroups: List<GroupEntity> = emptyList(),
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
    private val snackbarMessageFlow = MutableStateFlow<String?>(null)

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
                repository.observeLessonsForGroup(groupId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val baseDataFlow = combine(
        repository.prefsFlow,
        repository.observeAllGroups(),
        lessonsFlow,
        connectivity.isOnline,
        repository.isSyncing
    ) { prefs, groups, lessons, isOnline, isSyncing ->
        _prefsLoaded.value = true
        BaseBundle(prefs, groups, lessons, isOnline, isSyncing)
    }

    private val uiControlsFlow = combine(
        searchQueryFlow,
        courseFilterFlow,
        selectedDateFlow,
        isGroupsLoadingFlow,
        groupsErrorFlow
    ) { query, course, date, groupsLoading, groupsError ->
        ControlsBundle(query, course, date, groupsLoading, groupsError)
    }

    val uiState: StateFlow<MainUiState> = combine(
        baseDataFlow,
        uiControlsFlow,
        tickerFlow,
        snackbarMessageFlow
    ) { base, controls, nowMillis, snackbar ->
        val trimmedQuery = controls.query.trim().lowercase()
        val filtered = base.groups.filter { group ->
            val matchesCourse = when (controls.course) {
                0 -> true
                5 -> group.course >= 5
                else -> group.course == controls.course
            }
            val matchesQuery = trimmedQuery.isEmpty() || group.searchKey.contains(trimmedQuery)
            matchesCourse && matchesQuery
        }

        val snapshot = ScheduleEngine.calculate(
            lessons = base.lessons,
            subgroupFilter = base.prefs.subgroupFilter,
            showNextDuringCurrent = base.prefs.showNextDuringCurrent,
            nowMillis = nowMillis
        )

        val daySlots = ScheduleEngine.groupDaySlots(
            lessons = base.lessons,
            subgroupFilter = base.prefs.subgroupFilter,
            date = controls.date
        )

        val lessonDays = ScheduleEngine.lessonDaysInSet(base.lessons, base.prefs.subgroupFilter)
        val weekDays = ScheduleEngine.weekDaysOf(controls.date)

        MainUiState(
            prefs = base.prefs,
            isPrefsLoaded = _prefsLoaded.value,
            allGroups = base.groups,
            filteredGroups = filtered,
            lessons = base.lessons,
            searchQuery = controls.query,
            courseFilter = controls.course,
            selectedDate = controls.date,
            weekDays = weekDays,
            daySlots = daySlots,
            lessonDays = lessonDays,
            snapshot = snapshot,
            isOnline = base.isOnline,
            isSyncing = base.isSyncing,
            isGroupsLoading = controls.groupsLoading,
            groupsError = controls.groupsError,
            snackbarMessage = snackbar,
            nowMillis = nowMillis
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    val snackbarMessage: StateFlow<String?> = snackbarMessageFlow.asStateFlow()

    init {
        viewModelScope.launch {
            refreshGroups(force = false)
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

    fun refreshGroups(force: Boolean) {
        if (isGroupsLoadingFlow.value) return
        viewModelScope.launch {
            isGroupsLoadingFlow.value = true
            groupsErrorFlow.value = null
            when (val result = repository.refreshGroups(force = force)) {
                is SyncResult.Error -> {
                    groupsErrorFlow.value = result.message
                }
                is SyncResult.Success, SyncResult.Skipped -> {
                    groupsErrorFlow.value = null
                }
            }
            isGroupsLoadingFlow.value = false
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
                    snackbarMessageFlow.value = "Расписание обновлено"
                }
                is SyncResult.Error -> {
                    snackbarMessageFlow.value = "${result.message}. Показан кэш"
                }
                SyncResult.Skipped -> Unit
            }
        }
    }

    fun setSubgroupFilter(subgroup: Int) {
        viewModelScope.launch {
            repository.setSubgroupFilter(subgroup)
        }
    }

    fun setShowNextDuringCurrent(enabled: Boolean) {
        viewModelScope.launch {
            repository.setShowNextDuringCurrent(enabled)
        }
    }

    fun setUseDynamicColors(enabled: Boolean) {
        viewModelScope.launch {
            repository.setUseDynamicColors(enabled)
        }
    }

    fun showMessage(message: String) {
        snackbarMessageFlow.value = message
    }

    fun clearMessage() {
        snackbarMessageFlow.value = null
    }

    private data class BaseBundle(
        val prefs: UserPrefs,
        val groups: List<GroupEntity>,
        val lessons: List<LessonEntity>,
        val isOnline: Boolean,
        val isSyncing: Boolean
    )

    private data class ControlsBundle(
        val query: String,
        val course: Int,
        val date: LocalDate,
        val groupsLoading: Boolean,
        val groupsError: String?
    )
}
