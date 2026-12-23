package ru.dstu.schedule.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dstu.schedule.domain.LessonSlot
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.ui.MainUiState
import ru.dstu.schedule.ui.components.GapDividerRow
import ru.dstu.schedule.ui.components.LessonCard
import ru.dstu.schedule.ui.theme.LocalLessonTypePalette
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: MainUiState,
    onOpenGroupPicker: () -> Unit,
    onRefresh: () -> Unit,
    onTeacherClick: (teacherId: Int, teacherName: String) -> Unit
) {
    val today = Instant.ofEpochMilli(state.nowMillis).atZone(ScheduleEngine.MOSCOW_ZONE).toLocalDate()
    val weekSubtitle = buildWeekSubtitle(state.prefs.curWeekNumber, state.prefs.curWeekTypeName)

    Column(modifier = Modifier.fillMaxSize()) {
        // Quiet Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.clickable(onClick = onOpenGroupPicker)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.prefs.selectedGroupName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Сменить группу",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (weekSubtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = weekSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalLessonTypePalette.current.mutedText
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                enabled = !state.isSyncing
            ) {
                if (state.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Обновить расписание",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Pull-to-refresh main content
        PullToRefreshBox(
            isRefreshing = state.isSyncing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.isOnline || state.prefs.pendingSync) {
                    item(key = "sync_status_banner") {
                        OfflineStatusBanner(
                            isOnline = state.isOnline,
                            lastSyncLabel = ScheduleEngine.computeRelativeSyncLabel(
                                state.prefs.lastSyncedAtMillis,
                                state.nowMillis
                            ),
                            errorMessage = state.prefs.lastSyncError
                        )
                    }
                }

                val primary = state.snapshot.displayPrimary
                if (primary == null) {
                    item(key = "empty_home") {
                        EmptyScheduleCard(
                            hasCachedLessons = state.lessons.isNotEmpty(),
                            isSyncing = state.isSyncing,
                            onRefresh = onRefresh
                        )
                    }
                } else {
                    item(key = "hero_lesson") {
                        LessonCard(
                            slot = primary,
                            isHero = true,
                            statusLabel = state.snapshot.primaryStatusLabel,
                            detailLabel = state.snapshot.primaryDetailLabel,
                            isOngoing = state.snapshot.isPrimaryOngoing,
                            progressFraction = state.snapshot.progressFraction,
                            onTeacherClick = onTeacherClick
                        )
                    }

                    val secondaryList = state.snapshot.upcomingSlots
                        .filter { it.startEpochMillis != primary.startEpochMillis }
                        .take(6)

                    if (secondaryList.isNotEmpty()) {
                        item(key = "upcoming_label") {
                            Text(
                                text = "Далее",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 4.dp)
                            )
                        }

                        var previous: LessonSlot = primary
                        secondaryList.forEach { slot ->
                            val prev = previous
                            val gapLabel = ScheduleEngine.formatGapLabel(prev, slot, today)
                            item(key = "gap_${prev.startEpochMillis}_${slot.startEpochMillis}") {
                                GapDividerRow(label = gapLabel)
                            }
                            item(key = "slot_${slot.startEpochMillis}_${slot.endEpochMillis}") {
                                LessonCard(
                                    slot = slot,
                                    isHero = false,
                                    onTeacherClick = onTeacherClick
                                )
                            }
                            previous = slot
                        }
                    }

                    item(key = "sync_footer") {
                        Text(
                            text = buildSyncFooter(
                                state.prefs.lastSyncedAtMillis,
                                state.nowMillis,
                                state.lessons.size
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLessonTypePalette.current.mutedText,
                            modifier = Modifier.padding(top = 16.dp, start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineStatusBanner(
    isOnline: Boolean,
    lastSyncLabel: String,
    errorMessage: String?
) {
    val text = when {
        !isOnline -> "Нет интернета. Показано сохранённое расписание ($lastSyncLabel), обновится при появлении сети"
        errorMessage != null -> "$errorMessage. Повторим автоматически при стабильном соединении"
        else -> "Ожидается обновление расписания из сети"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun EmptyScheduleCard(
    hasCachedLessons: Boolean,
    isSyncing: Boolean,
    onRefresh: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (hasCachedLessons) "Ближайших пар нет" else "Расписание пока не загружено",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasCachedLessons) {
                    "В сохранённом расписании не осталось будущих занятий. Обновите данные, чтобы проверить изменения"
                } else {
                    "Подключитесь к интернету и нажмите «Обновить», чтобы сохранить расписание на устройство"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRefresh,
                enabled = !isSyncing,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (isSyncing) "Обновление" else "Обновить")
            }
        }
    }
}

private fun buildWeekSubtitle(weekNumber: Int, weekTypeName: String): String {
    val parts = buildList {
        if (weekNumber > 0) add("$weekNumber неделя")
        if (weekTypeName.isNotBlank()) add(weekTypeName.lowercase())
    }
    return parts.joinToString(", ")
}

private fun buildSyncFooter(
    lastSyncedAtMillis: Long,
    nowMillis: Long,
    cachedLessonsCount: Int
): String {
    val syncLabel = ScheduleEngine.computeRelativeSyncLabel(lastSyncedAtMillis, nowMillis)
    return if (cachedLessonsCount > 0) {
        "Обновлено: $syncLabel, в кэше занятий: $cachedLessonsCount"
    } else {
        "Обновлено: $syncLabel"
    }
}
