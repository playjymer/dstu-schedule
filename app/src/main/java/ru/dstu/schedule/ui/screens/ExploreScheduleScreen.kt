package ru.dstu.schedule.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.dstu.schedule.data.local.GroupEntity
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.ui.InspectedTarget
import ru.dstu.schedule.ui.MainUiState
import ru.dstu.schedule.ui.theme.LocalLessonTypePalette
import java.time.Instant
import java.time.LocalDate

@Composable
fun ExploreScheduleScreen(
    target: InspectedTarget,
    state: MainUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onMakePrimaryGroup: (GroupEntity) -> Unit,
    onTeacherClick: (teacherId: Int, teacherName: String) -> Unit
) {
    val today = Instant.ofEpochMilli(state.nowMillis).atZone(ScheduleEngine.MOSCOW_ZONE).toLocalDate()
    val isTeacher = target is InspectedTarget.TeacherTarget
    val title = when (target) {
        is InspectedTarget.TeacherTarget -> target.name
        is InspectedTarget.GroupTarget -> target.group.name
    }
    val subtitle = when (target) {
        is InspectedTarget.TeacherTarget -> target.department.ifBlank { "Преподаватель ДГТУ" }
        is InspectedTarget.GroupTarget -> buildList {
            if (target.group.faculty.isNotBlank()) add(target.group.faculty)
            if (target.group.course > 0) add("${target.group.course} курс")
        }.joinToString(", ")
    }
    val isAlreadyPrimary = target is InspectedTarget.GroupTarget &&
        target.group.id == state.prefs.selectedGroupId

    val workload = remember(state.inspectedLessons, state.inspectedDate, isTeacher) {
        if (isTeacher) {
            ScheduleEngine.computeTeacherWorkload(state.inspectedLessons, state.inspectedDate)
        } else {
            null
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (target is InspectedTarget.GroupTarget && !isAlreadyPrimary) {
                    FilledTonalButton(
                        onClick = { onMakePrimaryGroup(target.group) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = "Сделать моей",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isExploreSyncing
                ) {
                    if (state.isExploreSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Обновить",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Teacher workload summary (compact 3-column tabular stats)
            if (workload != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        WorkloadStatCell(
                            label = "В этот день",
                            value = workload.todayPairs.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        WorkloadStatCell(
                            label = "За неделю",
                            value = workload.weekPairs.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        WorkloadStatCell(
                            label = "Групп",
                            value = workload.uniqueGroupsCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (state.exploreSyncError != null && state.inspectedLessons.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "${state.exploreSyncError}. Потяните вниз, чтобы повторить",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            SwipeableScheduleContent(
                titleSubtitle = if (isTeacher) "Нагрузка преподавателя" else "Просмотр группы",
                lessons = state.inspectedLessons,
                subgroupFilter = 0,
                selectedDate = state.inspectedDate,
                today = today,
                nowMillis = state.nowMillis,
                isRefreshing = state.isExploreSyncing,
                showGroupInsteadOfTeacher = isTeacher,
                onSelectDate = onSelectDate,
                onPrevWeek = onPrevWeek,
                onNextWeek = onNextWeek,
                onJumpToToday = onJumpToToday,
                onRefresh = onRefresh,
                onTeacherClick = if (isTeacher) null else onTeacherClick
            )
        }
    }
}

@Composable
private fun WorkloadStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalLessonTypePalette.current.mutedText,
            maxLines = 1
        )
    }
}
