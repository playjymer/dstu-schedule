package ru.dstu.schedule.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import ru.dstu.schedule.DstuScheduleApp
import ru.dstu.schedule.MainActivity
import ru.dstu.schedule.R
import ru.dstu.schedule.data.local.ScheduleOwnerKey
import ru.dstu.schedule.data.local.UserPrefs
import ru.dstu.schedule.domain.LessonSlot
import ru.dstu.schedule.domain.LessonType
import ru.dstu.schedule.domain.ScheduleEngine
import ru.dstu.schedule.domain.UpcomingScheduleSnapshot
import java.time.Instant
import java.time.LocalDate

object WidgetUpdater {

    const val ACTION_REFRESH_WIDGET = "ru.dstu.schedule.action.REFRESH_WIDGET"
    private const val RC_OPEN_APP = 31001
    private const val RC_REFRESH_NEXT = 31002
    private const val RC_REFRESH_TWO = 31003
    private const val RC_REFRESH_SLIM = 31004

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as? DstuScheduleApp ?: return
        val manager = AppWidgetManager.getInstance(appContext)

        val nextClassIds = manager.getAppWidgetIds(
            ComponentName(appContext, NextClassWidgetProvider::class.java)
        )
        val nextTwoIds = manager.getAppWidgetIds(
            ComponentName(appContext, NextTwoClassesWidgetProvider::class.java)
        )
        val slimNextIds = manager.getAppWidgetIds(
            ComponentName(appContext, SlimNextClassWidgetProvider::class.java)
        )
        val smallNextIds = manager.getAppWidgetIds(
            ComponentName(appContext, SmallNextClassWidgetProvider::class.java)
        )
        val smallTwoIds = manager.getAppWidgetIds(
            ComponentName(appContext, SmallNextTwoWidgetProvider::class.java)
        )

        if (nextClassIds.isEmpty() &&
            nextTwoIds.isEmpty() &&
            slimNextIds.isEmpty() &&
            smallNextIds.isEmpty() &&
            smallTwoIds.isEmpty()
        ) {
            WidgetAlarmScheduler.cancel(appContext)
            return
        }

        val prefs = app.container.preferences.getPrefs()
        val lessons = if (prefs.selectedGroupId != null) {
            app.container.repository.getLessonsSync(ScheduleOwnerKey.group(prefs.selectedGroupId))
        } else {
            emptyList()
        }

        val now = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(ScheduleEngine.MOSCOW_ZONE).toLocalDate()
        val snapshot = ScheduleEngine.calculate(
            lessons = lessons,
            subgroupFilter = prefs.subgroupFilter,
            showNextDuringCurrent = prefs.showNextDuringCurrent,
            nowMillis = now
        )

        val useDynamic = prefs.useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        nextClassIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildNextClassViews(appContext, prefs, snapshot, useDynamic))
        }
        nextTwoIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildNextTwoViews(appContext, prefs, snapshot, useDynamic))
        }
        slimNextIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildSlimNextViews(appContext, prefs, snapshot, useDynamic))
        }
        smallNextIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildSmallNextViews(appContext, prefs, snapshot, useDynamic))
        }
        smallTwoIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildSmallTwoViews(appContext, prefs, snapshot, today, useDynamic))
        }

        if (prefs.hasSelectedGroup) {
            WidgetAlarmScheduler.scheduleNextUpdate(appContext, snapshot.nextRefreshEpochMillis)
        }
    }

    private fun buildNextClassViews(
        context: Context,
        prefs: UserPrefs,
        snapshot: UpcomingScheduleSnapshot,
        useDynamic: Boolean
    ): RemoteViews {
        val layoutId = if (useDynamic) R.layout.widget_next_class_dynamic else R.layout.widget_next_class
        val views = RemoteViews(context.packageName, layoutId)

        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppIntent(context))
        views.setOnClickPendingIntent(
            R.id.w_refresh_btn,
            createRefreshIntent(context, NextClassWidgetProvider::class.java, RC_REFRESH_NEXT)
        )

        if (!prefs.hasSelectedGroup) {
            views.setViewVisibility(R.id.w_live_dot, View.GONE)
            views.setTextViewText(R.id.w_header_status, context.getString(R.string.app_name))
            views.setTextViewText(R.id.w_group_name, "")
            views.setViewVisibility(R.id.w_content_card, View.GONE)
            views.setViewVisibility(R.id.w_footer_hint, View.GONE)
            views.setViewVisibility(R.id.w_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.w_empty_title, context.getString(R.string.widget_no_group_title))
            views.setTextViewText(R.id.w_empty_subtitle, context.getString(R.string.widget_no_group_subtitle))
            return views
        }

        views.setTextViewText(R.id.w_group_name, prefs.selectedGroupName)
        val primary = snapshot.displayPrimary
        if (primary == null) {
            views.setViewVisibility(R.id.w_live_dot, View.GONE)
            views.setTextViewText(R.id.w_header_status, "Нет занятий")
            views.setViewVisibility(R.id.w_content_card, View.GONE)
            views.setViewVisibility(R.id.w_footer_hint, View.GONE)
            views.setViewVisibility(R.id.w_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.w_empty_title, context.getString(R.string.widget_no_classes_title))
            views.setTextViewText(
                R.id.w_empty_subtitle,
                if (prefs.pendingSync) "Обновится при появлении сети" else context.getString(R.string.widget_no_classes_subtitle)
            )
            return views
        }

        val headerText = if (snapshot.isPrimaryOngoing && snapshot.primaryDetailLabel.isNotBlank()) {
            "${snapshot.primaryStatusLabel}, ${snapshot.primaryDetailLabel.replaceFirstChar { it.lowercase() }}"
        } else {
            snapshot.primaryStatusLabel
        }
        views.setViewVisibility(R.id.w_live_dot, if (snapshot.isPrimaryOngoing) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.w_header_status, headerText)
        views.setViewVisibility(R.id.w_empty_state, View.GONE)
        views.setViewVisibility(R.id.w_content_card, View.VISIBLE)

        views.setInt(R.id.w_stripe, "setColorFilter", context.getColor(lessonStripeColorRes(primary.primaryType)))
        views.setTextViewText(R.id.w_time, "${primary.startTime} – ${primary.endTime}")
        bindRoomChip(views, R.id.w_room, primary.primary.auditorium)
        views.setTextViewText(R.id.w_subject, primary.primary.cleanSubject)
        views.setTextViewText(R.id.w_meta, formatLessonMeta(primary))

        if (snapshot.isPrimaryOngoing) {
            val pct = (snapshot.progressFraction * 100f).toInt().coerceIn(2, 100)
            views.setViewVisibility(R.id.w_progress, View.VISIBLE)
            views.setProgressBar(R.id.w_progress, 100, pct, false)
        } else {
            views.setViewVisibility(R.id.w_progress, View.GONE)
        }

        val footer = when {
            snapshot.nextAfterPrimaryHint.isNotBlank() -> snapshot.nextAfterPrimaryHint
            snapshot.primaryDetailLabel.startsWith("Сейчас:") -> snapshot.primaryDetailLabel
            else -> ""
        }
        if (footer.isNotBlank()) {
            views.setViewVisibility(R.id.w_footer_hint, View.VISIBLE)
            views.setTextViewText(R.id.w_footer_hint, footer)
        } else {
            views.setViewVisibility(R.id.w_footer_hint, View.GONE)
        }

        return views
    }

    private fun buildNextTwoViews(
        context: Context,
        prefs: UserPrefs,
        snapshot: UpcomingScheduleSnapshot,
        useDynamic: Boolean
    ): RemoteViews {
        val layoutId = if (useDynamic) R.layout.widget_next_two_dynamic else R.layout.widget_next_two
        val views = RemoteViews(context.packageName, layoutId)

        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppIntent(context))
        views.setOnClickPendingIntent(
            R.id.w2_refresh_btn,
            createRefreshIntent(context, NextTwoClassesWidgetProvider::class.java, RC_REFRESH_TWO)
        )

        if (!prefs.hasSelectedGroup) {
            views.setViewVisibility(R.id.w2_live_dot, View.GONE)
            views.setTextViewText(R.id.w2_header_status, context.getString(R.string.app_name))
            views.setTextViewText(R.id.w2_group_name, "")
            views.setViewVisibility(R.id.w2_primary_card, View.GONE)
            views.setViewVisibility(R.id.w2_gap_label, View.GONE)
            views.setViewVisibility(R.id.w2_secondary_card, View.GONE)
            views.setViewVisibility(R.id.w2_only_one_hint, View.GONE)
            views.setViewVisibility(R.id.w2_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.w2_empty_title, context.getString(R.string.widget_no_group_title))
            views.setTextViewText(R.id.w2_empty_subtitle, context.getString(R.string.widget_no_group_subtitle))
            return views
        }

        views.setTextViewText(R.id.w2_group_name, prefs.selectedGroupName)
        val primary = snapshot.displayPrimary
        if (primary == null) {
            views.setViewVisibility(R.id.w2_live_dot, View.GONE)
            views.setTextViewText(R.id.w2_header_status, "Нет занятий")
            views.setViewVisibility(R.id.w2_primary_card, View.GONE)
            views.setViewVisibility(R.id.w2_gap_label, View.GONE)
            views.setViewVisibility(R.id.w2_secondary_card, View.GONE)
            views.setViewVisibility(R.id.w2_only_one_hint, View.GONE)
            views.setViewVisibility(R.id.w2_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.w2_empty_title, context.getString(R.string.widget_no_classes_title))
            views.setTextViewText(
                R.id.w2_empty_subtitle,
                if (prefs.pendingSync) "Обновится при появлении сети" else context.getString(R.string.widget_no_classes_subtitle)
            )
            return views
        }

        val headerText = if (snapshot.isPrimaryOngoing && snapshot.primaryDetailLabel.isNotBlank()) {
            "${snapshot.primaryStatusLabel}, ${snapshot.primaryDetailLabel.replaceFirstChar { it.lowercase() }}"
        } else {
            snapshot.primaryStatusLabel
        }
        views.setViewVisibility(R.id.w2_live_dot, if (snapshot.isPrimaryOngoing) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.w2_header_status, headerText)
        views.setViewVisibility(R.id.w2_empty_state, View.GONE)
        views.setViewVisibility(R.id.w2_primary_card, View.VISIBLE)

        views.setInt(R.id.w2_primary_stripe, "setColorFilter", context.getColor(lessonStripeColorRes(primary.primaryType)))
        views.setTextViewText(R.id.w2_primary_time, "${primary.startTime} – ${primary.endTime}")
        bindRoomChip(views, R.id.w2_primary_room, primary.primary.auditorium)
        views.setTextViewText(R.id.w2_primary_subject, primary.primary.cleanSubject)
        views.setTextViewText(R.id.w2_primary_meta, formatLessonMeta(primary))

        if (snapshot.isPrimaryOngoing) {
            val pct = (snapshot.progressFraction * 100f).toInt().coerceIn(2, 100)
            views.setViewVisibility(R.id.w2_primary_progress, View.VISIBLE)
            views.setProgressBar(R.id.w2_primary_progress, 100, pct, false)
        } else {
            views.setViewVisibility(R.id.w2_primary_progress, View.GONE)
        }

        val secondary = snapshot.displaySecondary
        if (secondary != null) {
            views.setViewVisibility(R.id.w2_only_one_hint, View.GONE)
            views.setViewVisibility(R.id.w2_gap_label, View.VISIBLE)
            views.setTextViewText(R.id.w2_gap_label, snapshot.gapBetweenLabel)

            views.setViewVisibility(R.id.w2_secondary_card, View.VISIBLE)
            views.setInt(R.id.w2_secondary_stripe, "setColorFilter", context.getColor(lessonStripeColorRes(secondary.primaryType)))
            views.setTextViewText(R.id.w2_secondary_time, "${secondary.startTime} – ${secondary.endTime}")
            bindRoomChip(views, R.id.w2_secondary_room, secondary.primary.auditorium)
            views.setTextViewText(R.id.w2_secondary_subject, secondary.primary.cleanSubject)
            views.setTextViewText(R.id.w2_secondary_meta, formatLessonMeta(secondary))
        } else {
            views.setViewVisibility(R.id.w2_gap_label, View.GONE)
            views.setViewVisibility(R.id.w2_secondary_card, View.GONE)
            views.setViewVisibility(R.id.w2_only_one_hint, View.VISIBLE)
        }

        return views
    }

    private fun buildSlimNextViews(
        context: Context,
        prefs: UserPrefs,
        snapshot: UpcomingScheduleSnapshot,
        useDynamic: Boolean
    ): RemoteViews {
        val layoutId = if (useDynamic) R.layout.widget_slim_next_dynamic else R.layout.widget_slim_next
        val views = RemoteViews(context.packageName, layoutId)
        val accentColor = context.getColor(if (useDynamic) R.color.widget_dyn_accent else R.color.widget_accent)

        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppIntent(context))
        views.setOnClickPendingIntent(
            R.id.ws_refresh_btn,
            createRefreshIntent(context, SlimNextClassWidgetProvider::class.java, RC_REFRESH_SLIM)
        )

        if (!prefs.hasSelectedGroup) {
            views.setInt(R.id.ws_stripe, "setColorFilter", accentColor)
            views.setTextViewText(R.id.ws_subject, context.getString(R.string.widget_no_group_title))
            views.setTextViewText(R.id.ws_time, context.getString(R.string.widget_no_group_subtitle))
            views.setViewVisibility(R.id.ws_status, View.GONE)
            views.setViewVisibility(R.id.ws_room, View.GONE)
            return views
        }

        val primary = snapshot.displayPrimary
        if (primary == null) {
            views.setInt(R.id.ws_stripe, "setColorFilter", context.getColor(R.color.lesson_other))
            views.setTextViewText(R.id.ws_subject, context.getString(R.string.widget_no_classes_title))
            views.setTextViewText(
                R.id.ws_time,
                if (prefs.pendingSync) "Обновится при появлении сети" else context.getString(R.string.widget_no_classes_subtitle)
            )
            views.setViewVisibility(R.id.ws_status, View.GONE)
            views.setViewVisibility(R.id.ws_room, View.GONE)
            return views
        }

        views.setInt(R.id.ws_stripe, "setColorFilter", context.getColor(lessonStripeColorRes(primary.primaryType)))
        views.setTextViewText(R.id.ws_subject, primary.primary.cleanSubject)
        views.setTextViewText(R.id.ws_time, "${primary.startTime} – ${primary.endTime}")
        val compactStatus = formatCompactStatus(snapshot)
        if (compactStatus.isNotBlank()) {
            views.setViewVisibility(R.id.ws_status, View.VISIBLE)
            views.setTextViewText(R.id.ws_status, compactStatus)
        } else {
            views.setViewVisibility(R.id.ws_status, View.GONE)
        }
        bindRoomChip(views, R.id.ws_room, primary.primary.auditorium)
        return views
    }

    private fun buildSmallNextViews(
        context: Context,
        prefs: UserPrefs,
        snapshot: UpcomingScheduleSnapshot,
        useDynamic: Boolean
    ): RemoteViews {
        val layoutId = if (useDynamic) R.layout.widget_small_next_dynamic else R.layout.widget_small_next
        val views = RemoteViews(context.packageName, layoutId)
        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppIntent(context))

        if (!prefs.hasSelectedGroup) {
            views.setViewVisibility(R.id.wsm_header_row, View.GONE)
            views.setViewVisibility(R.id.wsm_content_row, View.GONE)
            views.setViewVisibility(R.id.wsm_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.wsm_empty_title, context.getString(R.string.widget_no_group_title))
            views.setTextViewText(R.id.wsm_empty_subtitle, context.getString(R.string.widget_no_group_subtitle))
            return views
        }

        val primary = snapshot.displayPrimary
        if (primary == null) {
            views.setViewVisibility(R.id.wsm_header_row, View.GONE)
            views.setViewVisibility(R.id.wsm_content_row, View.GONE)
            views.setViewVisibility(R.id.wsm_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.wsm_empty_title, context.getString(R.string.widget_no_classes_title))
            views.setTextViewText(
                R.id.wsm_empty_subtitle,
                if (prefs.pendingSync) "Обновится при появлении сети" else context.getString(R.string.widget_no_classes_subtitle)
            )
            return views
        }

        views.setViewVisibility(R.id.wsm_empty_state, View.GONE)
        views.setViewVisibility(R.id.wsm_header_row, View.VISIBLE)
        views.setViewVisibility(R.id.wsm_content_row, View.VISIBLE)

        views.setViewVisibility(R.id.wsm_live_dot, if (snapshot.isPrimaryOngoing) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.wsm_status, formatCompactStatus(snapshot))
        bindRoomChip(views, R.id.wsm_room, primary.primary.auditorium)
        views.setInt(R.id.wsm_stripe, "setColorFilter", context.getColor(lessonStripeColorRes(primary.primaryType)))
        views.setTextViewText(R.id.wsm_time_start, primary.startTime)
        views.setTextViewText(R.id.wsm_time_end, "– ${primary.endTime}")
        views.setTextViewText(R.id.wsm_subject, primary.primary.cleanSubject)

        if (snapshot.isPrimaryOngoing) {
            val pct = (snapshot.progressFraction * 100f).toInt().coerceIn(2, 100)
            views.setViewVisibility(R.id.wsm_progress, View.VISIBLE)
            views.setProgressBar(R.id.wsm_progress, 100, pct, false)
            views.setViewVisibility(R.id.wsm_type_label, View.GONE)
        } else {
            views.setViewVisibility(R.id.wsm_progress, View.GONE)
            views.setViewVisibility(R.id.wsm_type_label, View.VISIBLE)
            val label = buildString {
                append(primary.primaryType.displayName)
                if (primary.primary.isReplacement) append(" (замена)")
            }
            views.setTextViewText(R.id.wsm_type_label, label)
        }
        return views
    }

    private fun buildSmallTwoViews(
        context: Context,
        prefs: UserPrefs,
        snapshot: UpcomingScheduleSnapshot,
        today: LocalDate,
        useDynamic: Boolean
    ): RemoteViews {
        val layoutId = if (useDynamic) R.layout.widget_small_two_dynamic else R.layout.widget_small_two
        val views = RemoteViews(context.packageName, layoutId)
        val accentColor = context.getColor(if (useDynamic) R.color.widget_dyn_accent else R.color.widget_accent)
        val secondaryTextColor = context.getColor(
            if (useDynamic) R.color.widget_dyn_text_secondary else R.color.widget_text_secondary
        )

        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppIntent(context))

        if (!prefs.hasSelectedGroup) {
            views.setViewVisibility(R.id.wst_slot1_row, View.GONE)
            views.setViewVisibility(R.id.wst_slot2_row, View.GONE)
            views.setViewVisibility(R.id.wst_only_one_hint, View.GONE)
            views.setViewVisibility(R.id.wst_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.wst_empty_title, context.getString(R.string.widget_no_group_title))
            views.setTextViewText(R.id.wst_empty_subtitle, context.getString(R.string.widget_no_group_subtitle))
            return views
        }

        val primary = snapshot.displayPrimary
        if (primary == null) {
            views.setViewVisibility(R.id.wst_slot1_row, View.GONE)
            views.setViewVisibility(R.id.wst_slot2_row, View.GONE)
            views.setViewVisibility(R.id.wst_only_one_hint, View.GONE)
            views.setViewVisibility(R.id.wst_empty_state, View.VISIBLE)
            views.setTextViewText(R.id.wst_empty_title, context.getString(R.string.widget_no_classes_title))
            views.setTextViewText(
                R.id.wst_empty_subtitle,
                if (prefs.pendingSync) "Обновится при появлении сети" else context.getString(R.string.widget_no_classes_subtitle)
            )
            return views
        }

        views.setViewVisibility(R.id.wst_empty_state, View.GONE)
        views.setViewVisibility(R.id.wst_slot1_row, View.VISIBLE)

        views.setInt(R.id.wst_stripe1, "setColorFilter", context.getColor(lessonStripeColorRes(primary.primaryType)))
        views.setTextViewText(R.id.wst_time1, formatCompactSlotTime(primary, today))
        views.setTextColor(R.id.wst_time1, if (snapshot.isPrimaryOngoing) accentColor else secondaryTextColor)
        bindRoomChip(views, R.id.wst_room1, primary.primary.auditorium)
        views.setTextViewText(R.id.wst_subject1, primary.primary.cleanSubject)

        val secondary = snapshot.displaySecondary
        if (secondary != null) {
            views.setViewVisibility(R.id.wst_only_one_hint, View.GONE)
            views.setViewVisibility(R.id.wst_slot2_row, View.VISIBLE)

            views.setInt(R.id.wst_stripe2, "setColorFilter", context.getColor(lessonStripeColorRes(secondary.primaryType)))
            views.setTextViewText(R.id.wst_time2, formatCompactSlotTime(secondary, today))
            views.setTextColor(R.id.wst_time2, secondaryTextColor)
            bindRoomChip(views, R.id.wst_room2, secondary.primary.auditorium)
            views.setTextViewText(R.id.wst_subject2, secondary.primary.cleanSubject)
        } else {
            views.setViewVisibility(R.id.wst_slot2_row, View.GONE)
            views.setViewVisibility(R.id.wst_only_one_hint, View.VISIBLE)
        }

        return views
    }

    private fun formatCompactStatus(snapshot: UpcomingScheduleSnapshot): String {
        return if (snapshot.isPrimaryOngoing && snapshot.primaryDetailLabel.isNotBlank()) {
            snapshot.primaryDetailLabel
        } else {
            snapshot.primaryStatusLabel
        }
    }

    private fun formatCompactSlotTime(slot: LessonSlot, today: LocalDate): String = when {
        slot.date == today -> slot.startTime
        slot.date == today.plusDays(1) -> "Завтра ${slot.startTime}"
        else -> "${ScheduleEngine.formatWeekdayDateRu(slot.date).substringBefore(',')} ${slot.startTime}"
    }

    private fun bindRoomChip(views: RemoteViews, viewId: Int, auditorium: String) {
        val cleaned = auditorium.trim()
        if (cleaned.isEmpty() || cleaned == "—") {
            views.setViewVisibility(viewId, View.GONE)
        } else {
            views.setViewVisibility(viewId, View.VISIBLE)
            views.setTextViewText(viewId, cleaned)
        }
    }

    private fun formatLessonMeta(slot: LessonSlot): String = buildString {
        append(slot.primaryType.shortLabel)
        if (slot.primary.teacherShort.isNotBlank()) {
            append(", ")
            append(slot.primary.teacherShort)
        }
        if (slot.primary.isReplacement) {
            append(" (замена)")
        }
        if (slot.parallel.isNotEmpty()) {
            append(" (+${slot.parallel.size})")
        }
    }

    private fun lessonStripeColorRes(type: LessonType): Int = when (type) {
        LessonType.LECTURE -> R.color.lesson_lecture
        LessonType.PRACTICE -> R.color.lesson_practice
        LessonType.LAB -> R.color.lesson_lab
        LessonType.CREDIT, LessonType.GRADED_CREDIT -> R.color.lesson_credit
        LessonType.EXAM -> R.color.lesson_exam
        LessonType.CONSULTATION, LessonType.OTHER -> R.color.lesson_other
    }

    private fun createOpenAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            RC_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createRefreshIntent(
        context: Context,
        providerClass: Class<*>,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, providerClass).apply {
            action = ACTION_REFRESH_WIDGET
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
