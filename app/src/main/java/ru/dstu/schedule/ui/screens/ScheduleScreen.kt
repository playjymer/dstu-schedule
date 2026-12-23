package ru.dstu.schedule.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import ru.dstu.schedule.data.local.LessonEntity
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.ui.MainUiState
import ru.dstu.schedule.ui.components.GapDividerRow
import ru.dstu.schedule.ui.components.LessonCard
import ru.dstu.schedule.ui.theme.LocalLessonTypePalette
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

private const val PAGER_COUNT = 731
private const val PAGER_BASE = 365

@Composable
fun ScheduleScreen(
    state: MainUiState,
    onSelectDate: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onRefresh: () -> Unit,
    onTeacherClick: (teacherId: Int, teacherName: String) -> Unit
) {
    val today = Instant.ofEpochMilli(state.nowMillis).atZone(ScheduleEngine.MOSCOW_ZONE).toLocalDate()
    SwipeableScheduleContent(
        titleSubtitle = state.prefs.selectedGroupName,
        lessons = state.lessons,
        subgroupFilter = state.prefs.subgroupFilter,
        selectedDate = state.selectedDate,
        today = today,
        nowMillis = state.nowMillis,
        isRefreshing = state.isSyncing,
        showGroupInsteadOfTeacher = false,
        onSelectDate = onSelectDate,
        onPrevWeek = onPrevWeek,
        onNextWeek = onNextWeek,
        onJumpToToday = onJumpToToday,
        onRefresh = onRefresh,
        onTeacherClick = onTeacherClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableScheduleContent(
    titleSubtitle: String,
    lessons: List<LessonEntity>,
    subgroupFilter: Int,
    selectedDate: LocalDate,
    today: LocalDate,
    nowMillis: Long,
    isRefreshing: Boolean,
    showGroupInsteadOfTeacher: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onRefresh: () -> Unit,
    onTeacherClick: ((teacherId: Int, teacherName: String) -> Unit)? = null
) {
    val anchorDate = remember { LocalDate.now(ScheduleEngine.MOSCOW_ZONE) }
    val weekDays = remember(selectedDate) { ScheduleEngine.weekDaysOf(selectedDate) }
    val lessonDays = remember(lessons, subgroupFilter) {
        ScheduleEngine.lessonDaysInSet(lessons, subgroupFilter)
    }

    val weekStart = weekDays.first()
    val weekEnd = weekDays.last()
    val rangeLabel = "${ScheduleEngine.formatShortDateRu(weekStart)} – ${ScheduleEngine.formatShortDateRu(weekEnd)}"
    val isCurrentWeek = today in weekDays
    val shortWeekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    val targetPage = (PAGER_BASE + ChronoUnit.DAYS.between(anchorDate, selectedDate).toInt())
        .coerceIn(0, PAGER_COUNT - 1)
    val pagerState = rememberPagerState(initialPage = targetPage) { PAGER_COUNT }

    // Sync pager -> selectedDate when user finishes swiping
    LaunchedEffect(pagerState.settledPage) {
        val pagedDate = anchorDate.plusDays((pagerState.settledPage - PAGER_BASE).toLong())
        if (pagedDate != selectedDate) {
            onSelectDate(pagedDate)
        }
    }

    // Sync selectedDate -> pager when user taps a day or week arrow
    LaunchedEffect(targetPage) {
        if (pagerState.currentPage != targetPage) {
            if (abs(pagerState.currentPage - targetPage) <= 14) {
                pagerState.animateScrollToPage(targetPage)
            } else {
                pagerState.scrollToPage(targetPage)
            }
        }
    }

    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Week navigation header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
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
                } else if (titleSubtitle.isNotBlank()) {
                    Text(
                        text = titleSubtitle,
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

        // Swipeable 7-day strip (horizontal drag flips weeks)
        AnimatedContent(
            targetState = weekDays,
            transitionSpec = {
                val forward = targetState.first() > initialState.first()
                if (forward) {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 3 } + fadeOut())
                }
            },
            label = "week_strip_transition",
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulated = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulated += dragAmount
                        },
                        onDragEnd = {
                            if (dragAccumulated < -72f) {
                                onNextWeek()
                            } else if (dragAccumulated > 72f) {
                                onPrevWeek()
                            }
                            dragAccumulated = 0f
                        },
                        onDragCancel = { dragAccumulated = 0f }
                    )
                }
        ) { days ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                days.forEachIndexed { index, day ->
                    val isSelected = day == selectedDate
                    val isToday = day == today
                    val hasLessons = day in lessonDays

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
        }

        // Swipeable day pages with pull-to-refresh
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageDate = anchorDate.plusDays((page - PAGER_BASE).toLong())
                val daySlots = remember(lessons, subgroupFilter, pageDate) {
                    ScheduleEngine.groupDaySlots(lessons, subgroupFilter, pageDate)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "day_header_$pageDate") {
                        val label = when (pageDate) {
                            today -> "Сегодня, ${ScheduleEngine.formatWeekdayDateRu(pageDate)}"
                            today.plusDays(1) -> "Завтра, ${ScheduleEngine.formatWeekdayDateRu(pageDate)}"
                            else -> ScheduleEngine.formatWeekdayDateRu(pageDate)
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                    }

                    if (daySlots.isEmpty()) {
                        item(key = "day_empty_$pageDate") {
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
                                        text = "Свайпните влево или вправо, чтобы перейти к другому дню",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        daySlots.forEachIndexed { idx, slot ->
                            if (idx > 0) {
                                val prev = daySlots[idx - 1]
                                val gap = ScheduleEngine.formatGapLabel(prev, slot, today)
                                item(key = "d_gap_${pageDate}_${prev.startEpochMillis}_${slot.startEpochMillis}") {
                                    GapDividerRow(label = gap)
                                }
                            }
                            item(key = "d_slot_${pageDate}_${slot.startEpochMillis}_${slot.endEpochMillis}") {
                                val ongoing = nowMillis >= slot.startEpochMillis && nowMillis < slot.endEpochMillis
                                LessonCard(
                                    slot = slot,
                                    isHero = ongoing,
                                    statusLabel = if (ongoing) "Сейчас идёт" else "",
                                    isOngoing = ongoing,
                                    progressFraction = if (ongoing) {
                                        val dur = maxOf(1L, slot.endEpochMillis - slot.startEpochMillis)
                                        (nowMillis - slot.startEpochMillis).toFloat() / dur.toFloat()
                                    } else {
                                        0f
                                    },
                                    showGroupInsteadOfTeacher = showGroupInsteadOfTeacher,
                                    onTeacherClick = onTeacherClick
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
