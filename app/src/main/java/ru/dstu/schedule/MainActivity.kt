package ru.dstu.schedule

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.dstu.schedule.ui.MainUiState
import ru.dstu.schedule.ui.MainViewModel
import ru.dstu.schedule.ui.screens.ExploreScheduleScreen
import ru.dstu.schedule.ui.screens.ExploreScreen
import ru.dstu.schedule.ui.screens.GroupPickerScreen
import ru.dstu.schedule.ui.screens.HomeScreen
import ru.dstu.schedule.ui.screens.ScheduleScreen
import ru.dstu.schedule.ui.screens.WidgetsAndSettingsScreen
import ru.dstu.schedule.ui.theme.DstuScheduleTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            DstuScheduleTheme(useDynamicColors = state.prefs.useDynamicColors) {
                DstuScheduleRoot(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }
}

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Главная", Icons.Rounded.Schedule, Icons.Outlined.Schedule),
    SCHEDULE("Расписание", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    EXPLORE("Поиск", Icons.Rounded.Search, Icons.Outlined.Search),
    WIDGETS("Виджеты", Icons.Rounded.Widgets, Icons.Outlined.Widgets)
}

@Composable
private fun DstuScheduleRoot(
    state: MainUiState,
    viewModel: MainViewModel
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showGroupPicker by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    if (!state.isPrefsLoaded) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    val mustPickGroup = !state.prefs.hasSelectedGroup
    if (mustPickGroup || showGroupPicker) {
        if (!mustPickGroup) {
            BackHandler { showGroupPicker = false }
        }
        GroupPickerScreen(
            state = state,
            canNavigateBack = !mustPickGroup,
            onBack = { showGroupPicker = false },
            onQueryChange = viewModel::updateSearchQuery,
            onCourseFilterChange = viewModel::setCourseFilter,
            onSelectGroup = { group ->
                viewModel.selectGroup(group) {
                    showGroupPicker = false
                    selectedTab = AppTab.HOME
                }
            },
            onRetryLoadGroups = { viewModel.refreshGroups(force = true) }
        )
        return
    }

    val inspected = state.inspectedTarget
    if (inspected != null) {
        BackHandler { viewModel.closeInspectedSchedule() }
        ExploreScheduleScreen(
            target = inspected,
            state = state,
            onBack = viewModel::closeInspectedSchedule,
            onRefresh = viewModel::refreshInspectedSchedule,
            onSelectDate = viewModel::selectInspectedDate,
            onPrevWeek = { viewModel.shiftInspectedWeek(-1) },
            onNextWeek = { viewModel.shiftInspectedWeek(1) },
            onJumpToToday = viewModel::jumpInspectedToToday,
            onMakePrimaryGroup = { group ->
                viewModel.selectGroup(group) {
                    viewModel.closeInspectedSchedule()
                    selectedTab = AppTab.HOME
                }
            },
            onTeacherClick = { teacherId, teacherName ->
                viewModel.openTeacherSchedule(teacherId, teacherName)
            }
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                AppTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                AppTab.HOME -> HomeScreen(
                    state = state,
                    onOpenGroupPicker = { showGroupPicker = true },
                    onRefresh = viewModel::refreshScheduleNow,
                    onTeacherClick = { id, name -> viewModel.openTeacherSchedule(id, name) }
                )
                AppTab.SCHEDULE -> ScheduleScreen(
                    state = state,
                    onSelectDate = viewModel::selectDate,
                    onPrevWeek = { viewModel.shiftWeek(-1) },
                    onNextWeek = { viewModel.shiftWeek(1) },
                    onJumpToToday = viewModel::jumpToToday,
                    onRefresh = viewModel::refreshScheduleNow,
                    onTeacherClick = { id, name -> viewModel.openTeacherSchedule(id, name) }
                )
                AppTab.EXPLORE -> ExploreScreen(
                    state = state,
                    onModeChange = viewModel::setExploreMode,
                    onQueryChange = viewModel::updateExploreQuery,
                    onCourseFilterChange = viewModel::setExploreCourseFilter,
                    onTeacherClick = { teacher ->
                        viewModel.openTeacherSchedule(teacher.id, teacher.name, teacher.department)
                    },
                    onGroupClick = { group -> viewModel.openOtherGroupSchedule(group) },
                    onRefreshDirectories = viewModel::refreshExploreDirectory
                )
                AppTab.WIDGETS -> WidgetsAndSettingsScreen(
                    state = state,
                    onOpenGroupPicker = { showGroupPicker = true },
                    onSubgroupChange = viewModel::setSubgroupFilter,
                    onShowNextDuringCurrentChange = viewModel::setShowNextDuringCurrent,
                    onUseDynamicColorsChange = viewModel::setUseDynamicColors,
                    onNotificationsEnabledChange = viewModel::setNotificationsEnabled,
                    onRefreshNow = viewModel::refreshScheduleNow,
                    onShowMessage = viewModel::showMessage
                )
            }
        }
    }
}
