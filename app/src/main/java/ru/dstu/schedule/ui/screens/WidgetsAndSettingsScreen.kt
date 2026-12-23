package ru.dstu.schedule.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.notify.ScheduleNotifier
import ru.dstu.schedule.ui.MainUiState
import ru.dstu.schedule.ui.components.NextClassWidgetPreview
import ru.dstu.schedule.ui.components.NextTwoClassesWidgetPreview
import ru.dstu.schedule.ui.components.SlimNextClassWidgetPreview
import ru.dstu.schedule.ui.components.SmallNextClassWidgetPreview
import ru.dstu.schedule.ui.components.SmallNextTwoWidgetPreview
import ru.dstu.schedule.ui.theme.LocalLessonTypePalette
import ru.dstu.schedule.widget.NextClassWidgetProvider
import ru.dstu.schedule.widget.NextTwoClassesWidgetProvider
import ru.dstu.schedule.widget.SlimNextClassWidgetProvider
import ru.dstu.schedule.widget.SmallNextClassWidgetProvider
import ru.dstu.schedule.widget.SmallNextTwoWidgetProvider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetsAndSettingsScreen(
    state: MainUiState,
    onOpenGroupPicker: () -> Unit,
    onSubgroupChange: (Int) -> Unit,
    onShowNextDuringCurrentChange: (Boolean) -> Unit,
    onUseDynamicColorsChange: (Boolean) -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onRefreshNow: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationsEnabledChange(granted)
        if (!granted) {
            onShowMessage("Разрешите уведомления в настройках системы, чтобы получать оповещения о заменах")
        }
    }

    fun toggleNotifications(newEnabled: Boolean) {
        if (!newEnabled) {
            onNotificationsEnabledChange(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ScheduleNotifier.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onNotificationsEnabledChange(true)
        }
    }

    fun pinWidget(providerClass: Class<*>) {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, providerClass)
        if (manager.isRequestPinAppWidgetSupported) {
            val accepted = manager.requestPinAppWidget(provider, null, null)
            if (accepted) {
                onShowMessage("Подтвердите размещение виджета на главном экране")
            } else {
                onShowMessage("Откройте виджеты на главном экране и выберите «ДГТУ Расписание»")
            }
        } else {
            onShowMessage("Удерживайте пустое место на главном экране, выберите «Виджеты» и найдите «ДГТУ Расписание»")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "widgets_heading") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Виджеты на главный экран",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Обновляются автоматически по кэшу и при появлении интернета",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Compact widgets section
        item(key = "compact_widgets_heading") {
            Text(
                text = "Компактные",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // Widget 3: Slim 4x1
        item(key = "widget_preview_slim") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Следующая пара",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "4×1",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLessonTypePalette.current.mutedText
                    )
                }
                SlimNextClassWidgetPreview(snapshot = state.snapshot)
                Button(
                    onClick = { pinWidget(SlimNextClassWidgetProvider::class.java) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Добавить на экран")
                }
            }
        }

        // Widgets 4 & 5: Two square 2x2 tiles side by side
        item(key = "widget_preview_small_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Одна пара",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "2×2",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLessonTypePalette.current.mutedText
                        )
                    }
                    SmallNextClassWidgetPreview(snapshot = state.snapshot)
                    Button(
                        onClick = { pinWidget(SmallNextClassWidgetProvider::class.java) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Добавить")
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Две пары",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "2×2",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLessonTypePalette.current.mutedText
                        )
                    }
                    SmallNextTwoWidgetPreview(
                        snapshot = state.snapshot,
                        nowMillis = state.nowMillis
                    )
                    Button(
                        onClick = { pinWidget(SmallNextTwoWidgetProvider::class.java) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Добавить")
                    }
                }
            }
        }

        // Large widgets section
        item(key = "large_widgets_heading") {
            Text(
                text = "Подробные",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        // Widget 1: Next Class (4x2)
        item(key = "widget_preview_1") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Следующая пара",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "4×2",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLessonTypePalette.current.mutedText
                    )
                }
                NextClassWidgetPreview(
                    groupName = state.prefs.selectedGroupName,
                    snapshot = state.snapshot
                )
                Button(
                    onClick = { pinWidget(NextClassWidgetProvider::class.java) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Добавить виджет на экран")
                }
            }
        }

        // Widget 2: Next Two Classes
        item(key = "widget_preview_2") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Следующие две пары",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "4×3",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLessonTypePalette.current.mutedText
                    )
                }
                NextTwoClassesWidgetPreview(
                    groupName = state.prefs.selectedGroupName,
                    snapshot = state.snapshot
                )
                Button(
                    onClick = { pinWidget(NextTwoClassesWidgetProvider::class.java) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Добавить виджет на экран")
                }
            }
        }

        // Settings section
        item(key = "settings_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Настройки",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        // Group picker row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenGroupPicker)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Учебная группа",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val sub = buildList {
                                    if (state.prefs.selectedGroupName.isNotBlank()) add(state.prefs.selectedGroupName)
                                    if (state.prefs.selectedGroupFaculty.isNotBlank()) add(state.prefs.selectedGroupFaculty)
                                }.joinToString(", ")
                                Text(
                                    text = sub.ifBlank { "Не выбрана" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        // Subgroup selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Подгруппа",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val options = listOf(0 to "Все", 1 to "1-я", 2 to "2-я")
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                options.forEachIndexed { index, (value, label) ->
                                    SegmentedButton(
                                        selected = state.prefs.subgroupFilter == value,
                                        onClick = { onSubgroupChange(value) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = options.size
                                        )
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        // Show next class during ongoing
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onShowNextDuringCurrentChange(!state.prefs.showNextDuringCurrent) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "Во время пары показывать следующую",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Вместо прогресса текущей пары виджет сразу переключится на следующую",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.prefs.showNextDuringCurrent,
                                onCheckedChange = onShowNextDuringCurrentChange
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        // Schedule change notifications toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { toggleNotifications(!state.prefs.notificationsEnabled) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "Уведомления об изменениях",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Замены, отмены, новые пары и смена аудитории при обновлении",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.prefs.notificationsEnabled,
                                onCheckedChange = ::toggleNotifications
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onUseDynamicColorsChange(!state.prefs.useDynamicColors) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Text(
                                        text = "Цвета обоев Material You",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Палитра приложения и виджетов подстраивается под систему",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = state.prefs.useDynamicColors,
                                    onCheckedChange = onUseDynamicColorsChange
                                )
                            }
                        }
                    }
                }
            }
        }

        // Cache & Sync Info
        item(key = "cache_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Кэш и обновление",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val syncText = ScheduleEngine.computeRelativeSyncLabel(
                            state.prefs.lastSyncedAtMillis,
                            state.nowMillis
                        )
                        CacheMetaRow("Последнее обновление", syncText)
                        CacheMetaRow("Пар в кэше", state.lessons.size.toString())
                        if (state.prefs.serverUploadedAt.isNotBlank()) {
                            val cleanDate = state.prefs.serverUploadedAt.replace("T", " ").take(16)
                            CacheMetaRow("Обновлено в ДГТУ", cleanDate)
                        }
                        CacheMetaRow("Состояние сети", if (state.isOnline) "Онлайн" else "Офлайн")
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onRefreshNow,
                            enabled = !state.isSyncing,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (state.isSyncing) "Обновление" else "Обновить сейчас")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CacheMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
