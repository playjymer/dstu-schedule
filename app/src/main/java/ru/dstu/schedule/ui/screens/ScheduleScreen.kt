package ru.dstu.schedule.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.ui.MainUiState
import ru.dstu.schedule.ui.components.GapDividerRow
import ru.dstu.schedule.ui.components.LessonCard
import ru.dstu.schedule.ui.theme.LocalLessonTypePalette
import java.time.Instant
import java.time.LocalDate

@Composable
fun ScheduleScreen(
    state: MainUiState,
    onSelectDate: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit
) {
    val today = Instant.ofEpochMilli(state.nowMillis).atZone(ScheduleEngine.MOSCOW_ZONE).toLocalDate()
    val weekStart = state.weekDays.first()
    val weekEnd = state.weekDays.last()
    val rangeLabel = "${ScheduleEngine.formatShortDateRu(weekStart)} – ${ScheduleEngine.formatShortDateRu(weekEnd)}"
    val isCurrentWeek = today in state.weekDays
    val shortWeekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    Column(modifier = Modifier.fillMaxSize()) {
        // Week navigation header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevWeek) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Предыдущая неделя"
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = rangeLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!isCurrentWeek) {
                    TextButton(
                        onClick = onJumpToToday,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(
                            text = "Сегодня",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Text(
                        text = state.prefs.selectedGroupName,
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalLessonTypePalette.current.mutedText
                    )
                }
            }
            IconButton(onClick = onNextWeek) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Следующая неделя"
                )
            }
        }

        // 7-day strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            state.weekDays.forEachIndexed { index, day ->
                val isSelected = day == state.selectedDate
                val isToday = day == today
                val hasLessons = day in state.lessonDays

                val bgColor = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isToday -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                }
                val fgColor = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val dotColor = when {
                    !hasLessons -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0f)
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.primary
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .clickable { onSelectDate(day) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = shortWeekdays[index],
                        style = MaterialTheme.typography.labelSmall,
                        color = fgColor.copy(alpha = if (isSelected) 0.85f else 0.72f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = fgColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }

        // Day Title & Lessons
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "day_header") {
                val label = when (state.selectedDate) {
                    today -> "Сегодня, ${ScheduleEngine.formatWeekdayDateRu(state.selectedDate)}"
                    today.plusDays(1) -> "Завтра, ${ScheduleEngine.formatWeekdayDateRu(state.selectedDate)}"
                    else -> ScheduleEngine.formatWeekdayDateRu(state.selectedDate)
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            if (state.daySlots.isEmpty()) {
                item(key = "day_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "В этот день пар нет",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Выберите другой день недели на полосе выше",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                state.daySlots.forEachIndexed { idx, slot ->
                    if (idx > 0) {
                        val prev = state.daySlots[idx - 1]
                        val gap = ScheduleEngine.formatGapLabel(prev, slot, today)
                        item(key = "d_gap_${prev.startEpochMillis}_${slot.startEpochMillis}") {
                            GapDividerRow(label = gap)
                        }
                    }
                    item(key = "d_slot_${slot.startEpochMillis}_${slot.endEpochMillis}") {
                        LessonCard(
                            slot = slot,
                            isHero = state.nowMillis >= slot.startEpochMillis && state.nowMillis < slot.endEpochMillis,
                            statusLabel = if (state.nowMillis >= slot.startEpochMillis && state.nowMillis < slot.endEpochMillis) {
                                "Сейчас идёт"
                            } else {
                                ""
                            },
                            isOngoing = state.nowMillis >= slot.startEpochMillis && state.nowMillis < slot.endEpochMillis,
                            progressFraction = if (state.nowMillis >= slot.startEpochMillis && state.nowMillis < slot.endEpochMillis) {
                                val dur = maxOf(1L, slot.endEpochMillis - slot.startEpochMillis)
                                (state.nowMillis - slot.startEpochMillis).toFloat() / dur.toFloat()
                            } else {
                                0f
                            }
                        )
                    }
                }
            }
        }
    }
}
