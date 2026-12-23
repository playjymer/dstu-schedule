package ru.dstu.schedule.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import ru.dstu.schedule.domain.LessonSlot
import ru.dstu.schedule.ui.theme.LocalLessonTypePalette

@Composable
fun LessonCard(
    slot: LessonSlot,
    modifier: Modifier = Modifier,
    isHero: Boolean = false,
    statusLabel: String = "",
    detailLabel: String = "",
    isOngoing: Boolean = false,
    progressFraction: Float = 0f,
    showGroupInsteadOfTeacher: Boolean = false,
    onTeacherClick: ((teacherId: Int, teacherName: String) -> Unit)? = null
) {
    val lessonPalette = LocalLessonTypePalette.current
    val stripeColor = lessonPalette.colorFor(slot.primaryType)
    val containerColor = if (isHero) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderStroke = if (isHero) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }

    val mergedGroups = if (showGroupInsteadOfTeacher) {
        slot.allLessons.map { it.groupName.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")
    } else {
        ""
    }
    val canClickTeacher = !showGroupInsteadOfTeacher &&
        onTeacherClick != null &&
        slot.primary.teacherId > 0 &&
        slot.primary.teacherShort.isNotBlank()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = borderStroke
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (isHero && (statusLabel.isNotBlank() || detailLabel.isNotBlank())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (statusLabel.isNotBlank()) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (detailLabel.isNotBlank()) {
                        Text(
                            text = detailLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(stripeColor)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "${slot.startTime} – ${slot.endTime}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (slot.lessonNumber > 0) {
                                Text(
                                    text = "${slot.lessonNumber}-я пара",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lessonPalette.mutedText,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }

                        if (slot.primary.auditorium.isNotBlank() && slot.primary.auditorium != "—") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isHero) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            ) {
                                Text(
                                    text = slot.primary.auditorium,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isHero) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = slot.primary.cleanSubject,
                        style = if (isHero) {
                            MaterialTheme.typography.titleLarge
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (isHero) 3 else 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val baseType = buildList {
                            add(slot.primaryType.displayName)
                            if (showGroupInsteadOfTeacher && mergedGroups.isNotBlank()) {
                                add(mergedGroups)
                            } else if (!showGroupInsteadOfTeacher && !canClickTeacher && slot.primary.teacherShort.isNotBlank()) {
                                add(slot.primary.teacherShort)
                            }
                            if (slot.primary.subgroup > 0) {
                                add("${slot.primary.subgroup} п/г")
                            }
                        }.joinToString(", ")

                        if (canClickTeacher) {
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${slot.primaryType.displayName}, ",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = slot.primary.teacherShort,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            val displayName = slot.primary.teacherFull.ifBlank { slot.primary.teacherShort }
                                            onTeacherClick?.invoke(slot.primary.teacherId, displayName)
                                        }
                                        .padding(horizontal = 2.dp, vertical = 1.dp)
                                )
                            }
                        } else {
                            Text(
                                text = baseType,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }

                        if (slot.primary.isReplacement) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "Замена",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (!showGroupInsteadOfTeacher && slot.parallel.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        slot.parallel.forEach { other ->
                            val otherSub = if (other.subgroup > 0) " (${other.subgroup} п/г)" else ""
                            val otherRoom = if (other.auditorium != "—" && other.auditorium.isNotBlank()) {
                                ", ${other.auditorium}"
                            } else {
                                ""
                            }
                            Text(
                                text = "Также: ${other.cleanSubject}$otherSub$otherRoom",
                                style = MaterialTheme.typography.bodySmall,
                                color = lessonPalette.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isHero && isOngoing) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progressFraction.coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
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
}

@Composable
fun GapDividerRow(
    label: String,
    modifier: Modifier = Modifier
) {
    if (label.isBlank()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = LocalLessonTypePalette.current.mutedText
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    }
}
