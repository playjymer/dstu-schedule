package ru.dstu.schedule.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dstu.schedule.domain.LessonSlot
import ru.dstu.schedule.domain.LessonType
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.domain.UpcomingScheduleSnapshot
import ru.dstu.schedule.ui.theme.LocalLessonTypePalette
import java.time.Instant
import java.time.LocalDate

@Composable
fun NextClassWidgetPreview(
    groupName: String,
    snapshot: UpcomingScheduleSnapshot,
    modifier: Modifier = Modifier
) {
    val primary = snapshot.displayPrimary
    val isLive = primary == null || snapshot.isPrimaryOngoing
    val statusText = when {
        primary == null -> "Сейчас идёт, ещё 32 мин"
        snapshot.isPrimaryOngoing && snapshot.primaryDetailLabel.isNotBlank() ->
            "${snapshot.primaryStatusLabel}, ${snapshot.primaryDetailLabel.replaceFirstChar { it.lowercase() }}"
        else -> snapshot.primaryStatusLabel
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            WidgetPreviewHeader(
                status = statusText,
                isLive = isLive,
                groupName = groupName.ifBlank { "ВИС11" }
            )
            Spacer(modifier = Modifier.height(8.dp))
            WidgetPreviewSlotCard(
                timeText = if (primary != null) "${primary.startTime} – ${primary.endTime}" else "10:15 – 11:50",
                room = if (primary != null) primary.primary.auditorium else "8-322",
                subject = if (primary != null) primary.primary.cleanSubject else "Физика",
                meta = if (primary != null) formatSlotMeta(primary) else "Лекция, Лемешко Г. Ф.",
                lessonType = primary?.primaryType ?: LessonType.LECTURE,
                isSecondary = false,
                showProgress = isLive,
                progress = if (primary != null) snapshot.progressFraction else 0.56f
            )
            val footer = if (primary != null) snapshot.nextAfterPrimaryHint else ""
            if (footer.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = footer,
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLessonTypePalette.current.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
fun NextTwoClassesWidgetPreview(
    groupName: String,
    snapshot: UpcomingScheduleSnapshot,
    modifier: Modifier = Modifier
) {
    val primary = snapshot.displayPrimary
    val secondary = snapshot.displaySecondary
    val isLive = primary == null || snapshot.isPrimaryOngoing
    val statusText = when {
        primary == null -> "Сейчас идёт, ещё 32 мин"
        snapshot.isPrimaryOngoing && snapshot.primaryDetailLabel.isNotBlank() ->
            "${snapshot.primaryStatusLabel}, ${snapshot.primaryDetailLabel.replaceFirstChar { it.lowercase() }}"
        else -> snapshot.primaryStatusLabel
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            WidgetPreviewHeader(
                status = statusText,
                isLive = isLive,
                groupName = groupName.ifBlank { "ВИС11" }
            )
            Spacer(modifier = Modifier.height(8.dp))
            WidgetPreviewSlotCard(
                timeText = if (primary != null) "${primary.startTime} – ${primary.endTime}" else "10:15 – 11:50",
                room = if (primary != null) primary.primary.auditorium else "8-322",
                subject = if (primary != null) primary.primary.cleanSubject else "Физика",
                meta = if (primary != null) formatSlotMeta(primary) else "Лекция, Лемешко Г. Ф.",
                lessonType = primary?.primaryType ?: LessonType.LECTURE,
                isSecondary = false,
                showProgress = isLive,
                progress = if (primary != null) snapshot.progressFraction else 0.62f
            )
            val gapText = when {
                primary == null -> "Перерыв 10 мин"
                secondary != null -> snapshot.gapBetweenLabel
                else -> ""
            }
            if (gapText.isNotBlank()) {
                Text(
                    text = gapText,
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLessonTypePalette.current.mutedText,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .wrapCenter()
                )
            }
            if (primary == null || secondary != null) {
                WidgetPreviewSlotCard(
                    timeText = if (secondary != null) "${secondary.startTime} – ${secondary.endTime}" else "12:00 – 13:35",
                    room = if (secondary != null) secondary.primary.auditorium else "1-305",
                    subject = if (secondary != null) secondary.primary.cleanSubject else "Дискретная математика",
                    meta = if (secondary != null) formatSlotMeta(secondary) else "Практика, Пожарская Е. Д.",
                    lessonType = secondary?.primaryType ?: LessonType.PRACTICE,
                    isSecondary = true,
                    showProgress = false,
                    progress = 0f
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Больше пар в расписании пока нет",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLessonTypePalette.current.mutedText,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
fun SlimNextClassWidgetPreview(
    snapshot: UpcomingScheduleSnapshot,
    modifier: Modifier = Modifier
) {
    val primary = snapshot.displayPrimary
    val palette = LocalLessonTypePalette.current
    val subject = primary?.primary?.cleanSubject ?: "Физика"
    val timeText = if (primary != null) "${primary.startTime} – ${primary.endTime}" else "10:15 – 11:50"
    val room = primary?.primary?.auditorium ?: "8-322"
    val statusText = compactStatusLabel(snapshot)
    val type = primary?.primaryType ?: LessonType.LECTURE

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(start = 12.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.colorFor(type))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 8.dp)
            ) {
                Text(
                    text = subject,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (statusText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            if (room.isNotBlank() && room != "—") {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = room,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun SmallNextClassWidgetPreview(
    snapshot: UpcomingScheduleSnapshot,
    modifier: Modifier = Modifier
) {
    val primary = snapshot.displayPrimary
    val palette = LocalLessonTypePalette.current
    val subject = primary?.primary?.cleanSubject ?: "Физика"
    val startTime = primary?.startTime ?: "10:15"
    val endTime = primary?.endTime ?: "11:50"
    val room = primary?.primary?.auditorium ?: "8-322"
    val type = primary?.primaryType ?: LessonType.LECTURE
    val isLive = primary == null || snapshot.isPrimaryOngoing
    val statusText = compactStatusLabel(snapshot)
    val progress = if (primary != null) snapshot.progressFraction else 0.62f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLive) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onPrimaryContainer)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (room.isNotBlank() && room != "—") {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = room,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.colorFor(type))
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = startTime,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 18.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "– $endTime",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.mutedText,
                                    maxLines = 1,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = subject,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    if (isLive) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(2.5.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    } else {
                        Text(
                            text = type.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SmallNextTwoWidgetPreview(
    snapshot: UpcomingScheduleSnapshot,
    nowMillis: Long,
    modifier: Modifier = Modifier
) {
    val today = Instant.ofEpochMilli(nowMillis).atZone(ScheduleEngine.MOSCOW_ZONE).toLocalDate()
    val primary = snapshot.displayPrimary
    val secondary = snapshot.displaySecondary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactTwoPreviewCard(
                timeText = if (primary != null) formatCompactTime(primary, today) else "10:15",
                room = primary?.primary?.auditorium ?: "8-322",
                subject = primary?.primary?.cleanSubject ?: "Физика",
                lessonType = primary?.primaryType ?: LessonType.LECTURE,
                isPrimary = true,
                highlightTime = primary == null || snapshot.isPrimaryOngoing,
                modifier = Modifier.weight(1f)
            )
            if (primary == null || secondary != null) {
                CompactTwoPreviewCard(
                    timeText = if (secondary != null) formatCompactTime(secondary, today) else "12:00",
                    room = secondary?.primary?.auditorium ?: "1-305",
                    subject = secondary?.primary?.cleanSubject ?: "Дискретная математика",
                    lessonType = secondary?.primaryType ?: LessonType.PRACTICE,
                    isPrimary = false,
                    highlightTime = false,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    text = "Далее пар нет",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLessonTypePalette.current.mutedText,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun WidgetPreviewHeader(
    status: String,
    isLive: Boolean,
    groupName: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLive) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimaryContainer)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = groupName,
            style = MaterialTheme.typography.labelMedium,
            color = LocalLessonTypePalette.current.mutedText,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun WidgetPreviewSlotCard(
    timeText: String,
    room: String,
    subject: String,
    meta: String,
    lessonType: LessonType,
    isSecondary: Boolean,
    showProgress: Boolean,
    progress: Float
) {
    val palette = LocalLessonTypePalette.current
    val bg = if (isSecondary) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val chipBg = if (isSecondary) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.primary
    }
    val chipFg = if (isSecondary) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.colorFor(lessonType))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (room.isNotBlank() && room != "—") {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = chipBg
                        ) {
                            Text(
                                text = room,
                                style = MaterialTheme.typography.labelSmall,
                                color = chipFg,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subject,
                    style = if (isSecondary) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (isSecondary) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showProgress) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0.02f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(2.5.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTwoPreviewCard(
    timeText: String,
    room: String,
    subject: String,
    lessonType: LessonType,
    isPrimary: Boolean,
    highlightTime: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLessonTypePalette.current
    val bg = if (isPrimary) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val chipBg = if (isPrimary) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val chipFg = if (isPrimary) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.colorFor(lessonType))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (highlightTime) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                    )
                    if (room.isNotBlank() && room != "—") {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = chipBg
                        ) {
                            Text(
                                text = room,
                                style = MaterialTheme.typography.labelSmall,
                                color = chipFg,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subject,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun Modifier.wrapCenter(): Modifier = this.padding(horizontal = 4.dp)

private fun compactStatusLabel(snapshot: UpcomingScheduleSnapshot): String = when {
    snapshot.displayPrimary == null -> "Ещё 32 мин"
    snapshot.isPrimaryOngoing && snapshot.primaryDetailLabel.isNotBlank() -> snapshot.primaryDetailLabel
    else -> snapshot.primaryStatusLabel
}

private fun formatCompactTime(slot: LessonSlot, today: LocalDate): String = when {
    slot.date == today -> slot.startTime
    slot.date == today.plusDays(1) -> "Завтра ${slot.startTime}"
    else -> "${ScheduleEngine.formatWeekdayDateRu(slot.date).substringBefore(',')} ${slot.startTime}"
}

private fun formatSlotMeta(slot: LessonSlot): String = buildString {
    append(slot.primaryType.shortLabel)
    if (slot.primary.teacherShort.isNotBlank()) {
        append(", ")
        append(slot.primary.teacherShort)
    }
    if (slot.primary.isReplacement) {
        append(" (замена)")
    }
}
