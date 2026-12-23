package ru.dstu.schedule.domain

import ru.dstu.schedule.data.local.LessonEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class LessonSlot(
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val dateIso: String,
    val date: LocalDate,
    val startTime: String,
    val endTime: String,
    val lessonNumber: Int,
    val primary: LessonEntity,
    val parallel: List<LessonEntity> = emptyList()
) {
    val primaryType: LessonType
        get() = LessonType.fromNameSafe(primary.lessonType)

    val allLessons: List<LessonEntity>
        get() = listOf(primary) + parallel
}

data class TeacherWorkloadSummary(
    val todayPairs: Int,
    val weekPairs: Int,
    val uniqueGroupsCount: Int,
    val totalSemesterPairs: Int
)

data class UpcomingScheduleSnapshot(
    val ongoingSlot: LessonSlot?,
    val displayPrimary: LessonSlot?,
    val displaySecondary: LessonSlot?,
    val upcomingSlots: List<LessonSlot>,
    val isPrimaryOngoing: Boolean,
    val progressFraction: Float,
    val primaryStatusLabel: String,
    val primaryDetailLabel: String,
    val secondaryStatusLabel: String,
    val gapBetweenLabel: String,
    val nextAfterPrimaryHint: String,
    val nextRefreshEpochMillis: Long
)

object ScheduleEngine {

    val MOSCOW_ZONE: ZoneId = ZoneId.of("Europe/Moscow")
    private val RU_LOCALE: Locale = Locale("ru", "RU")
    private const val FIVE_MIN_MS = 5 * 60 * 1000L
    private const val TWO_HOURS_MS = 2 * 60 * 60 * 1000L
    private const val SIX_HOURS_MS = 6 * 60 * 60 * 1000L
    private const val MIN_ALARM_DELAY_MS = 15_000L

    fun calculate(
        lessons: List<LessonEntity>,
        subgroupFilter: Int,
        showNextDuringCurrent: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = MOSCOW_ZONE
    ): UpcomingScheduleSnapshot {
        val nowInstant = Instant.ofEpochMilli(nowMillis)
        val today = nowInstant.atZone(zoneId).toLocalDate()

        val slots = buildSlots(lessons, subgroupFilter, zoneId)
        val ongoing = slots.firstOrNull { nowMillis >= it.startEpochMillis && nowMillis < it.endEpochMillis }
        val future = slots.filter { it.startEpochMillis > nowMillis }

        val displayPrimary: LessonSlot?
        val displaySecondary: LessonSlot?
        val isPrimaryOngoing: Boolean
        val progressFraction: Float
        val primaryStatusLabel: String
        val primaryDetailLabel: String
        val nextAfterHint: String

        if (ongoing != null && (!showNextDuringCurrent || future.isEmpty())) {
            displayPrimary = ongoing
            displaySecondary = future.firstOrNull()
            isPrimaryOngoing = true
            val duration = max(1L, ongoing.endEpochMillis - ongoing.startEpochMillis)
            val elapsed = (nowMillis - ongoing.startEpochMillis).coerceIn(0L, duration)
            progressFraction = elapsed.toFloat() / duration.toFloat()
            val remainingMin = max(1L, ((ongoing.endEpochMillis - nowMillis) + 59_999L) / 60_000L)
            primaryStatusLabel = "Сейчас идёт"
            primaryDetailLabel = "Ещё ${formatDurationRu(remainingMin)}"
            nextAfterHint = displaySecondary?.let { buildNextAfterHint(ongoing, it, today) }.orEmpty()
        } else {
            val next = future.firstOrNull()
            displayPrimary = next
            displaySecondary = future.getOrNull(1)
            isPrimaryOngoing = false
            progressFraction = 0f
            if (next != null) {
                primaryStatusLabel = formatStartLabel(next, nowMillis, today)
                primaryDetailLabel = if (ongoing != null) {
                    "Сейчас: ${ongoing.primary.cleanSubject}"
                } else {
                    formatSecondaryMeta(next, today)
                }
            } else {
                primaryStatusLabel = ""
                primaryDetailLabel = ""
            }
            nextAfterHint = ""
        }

        val secondaryStatusLabel = displaySecondary?.let { sec ->
            formatStartLabel(sec, nowMillis, today)
        }.orEmpty()

        val gapBetweenLabel = if (displayPrimary != null && displaySecondary != null) {
            formatGapLabel(displayPrimary, displaySecondary, today)
        } else {
            ""
        }

        val nextRefresh = computeNextRefreshMillis(
            ongoing = ongoing,
            nextFuture = future.firstOrNull(),
            nowMillis = nowMillis,
            today = today,
            zoneId = zoneId
        )

        val upcomingList = buildList {
            if (ongoing != null && displayPrimary?.startEpochMillis != ongoing.startEpochMillis) {
                add(ongoing)
            }
            future.take(12).forEach { slot ->
                if (none { it.startEpochMillis == slot.startEpochMillis }) {
                    add(slot)
                }
            }
        }

        return UpcomingScheduleSnapshot(
            ongoingSlot = ongoing,
            displayPrimary = displayPrimary,
            displaySecondary = displaySecondary,
            upcomingSlots = upcomingList,
            isPrimaryOngoing = isPrimaryOngoing,
            progressFraction = progressFraction,
            primaryStatusLabel = primaryStatusLabel,
            primaryDetailLabel = primaryDetailLabel,
            secondaryStatusLabel = secondaryStatusLabel,
            gapBetweenLabel = gapBetweenLabel,
            nextAfterPrimaryHint = nextAfterHint,
            nextRefreshEpochMillis = nextRefresh
        )
    }

    fun groupDaySlots(
        lessons: List<LessonEntity>,
        subgroupFilter: Int,
        date: LocalDate,
        zoneId: ZoneId = MOSCOW_ZONE
    ): List<LessonSlot> {
        val dateStr = date.toString()
        val filtered = lessons.filter { it.dateIso == dateStr }
        return buildSlots(filtered, subgroupFilter, zoneId)
    }

    fun lessonDaysInSet(
        lessons: List<LessonEntity>,
        subgroupFilter: Int
    ): Set<LocalDate> {
        return filterBySubgroup(lessons, subgroupFilter)
            .mapNotNull { runCatching { LocalDate.parse(it.dateIso) }.getOrNull() }
            .toSet()
    }

    fun buildSlots(
        lessons: List<LessonEntity>,
        subgroupFilter: Int,
        zoneId: ZoneId = MOSCOW_ZONE
    ): List<LessonSlot> {
        val filtered = filterBySubgroup(lessons, subgroupFilter)
        if (filtered.isEmpty()) return emptyList()

        return filtered
            .groupBy { it.startEpochMillis to it.endEpochMillis }
            .entries
            .sortedBy { (timePair, _) -> timePair.first }
            .map { (_, groupItems) ->
                val sortedItems = groupItems.sortedWith(
                    compareBy<LessonEntity>({ it.subgroup }, { it.lessonNumber }, { it.cleanSubject })
                )
                val first = sortedItems.first()
                val slotDate = runCatching { LocalDate.parse(first.dateIso) }
                    .getOrElse { Instant.ofEpochMilli(first.startEpochMillis).atZone(zoneId).toLocalDate() }
                LessonSlot(
                    startEpochMillis = first.startEpochMillis,
                    endEpochMillis = first.endEpochMillis,
                    dateIso = slotDate.toString(),
                    date = slotDate,
                    startTime = first.startTime,
                    endTime = first.endTime,
                    lessonNumber = first.lessonNumber,
                    primary = first,
                    parallel = sortedItems.drop(1)
                )
            }
    }

    private fun filterBySubgroup(
        lessons: List<LessonEntity>,
        subgroupFilter: Int
    ): List<LessonEntity> {
        return if (subgroupFilter == 1 || subgroupFilter == 2) {
            lessons.filter { it.subgroup == 0 || it.subgroup == subgroupFilter }
        } else {
            lessons
        }
    }

    fun formatGapLabel(
        first: LessonSlot,
        second: LessonSlot,
        today: LocalDate
    ): String {
        return if (first.date == second.date) {
            val gapMin = (second.startEpochMillis - first.endEpochMillis) / 60_000L
            when {
                gapMin <= 0L -> "Подряд"
                gapMin <= 25L -> "Перерыв ${formatDurationRu(gapMin)}"
                else -> "Окно ${formatDurationRu(gapMin)}"
            }
        } else {
            when {
                second.date == today.plusDays(1) -> "Завтра"
                second.date == first.date.plusDays(1) -> "На следующий день, ${formatShortDateRu(second.date)}"
                else -> formatWeekdayDateRu(second.date)
            }
        }
    }

    fun formatStartLabel(
        slot: LessonSlot,
        nowMillis: Long,
        today: LocalDate
    ): String {
        val diffMin = max(1L, ((slot.startEpochMillis - nowMillis) + 59_999L) / 60_000L)
        return when {
            slot.date == today && diffMin <= 120L -> "Через ${formatDurationRu(diffMin)}"
            slot.date == today -> "Сегодня"
            slot.date == today.plusDays(1) -> "Завтра"
            else -> formatWeekdayDateRu(slot.date)
        }
    }

    private fun formatSecondaryMeta(slot: LessonSlot, today: LocalDate): String {
        return if (slot.date == today) {
            "${slot.lessonNumber}-я пара"
        } else {
            formatShortDateRu(slot.date)
        }
    }

    private fun buildNextAfterHint(
        ongoing: LessonSlot,
        next: LessonSlot,
        today: LocalDate
    ): String {
        val whenPart = when {
            next.date == ongoing.date -> next.startTime
            next.date == today.plusDays(1) -> "завтра в ${next.startTime}"
            else -> "${formatWeekdayDateRu(next.date)} в ${next.startTime}"
        }
        val audPart = if (next.primary.auditorium != "—" && next.primary.auditorium.isNotBlank()) {
            " (${next.primary.auditorium})"
        } else {
            ""
        }
        return "Далее $whenPart: ${next.primary.cleanSubject}$audPart"
    }

    fun formatDurationRu(totalMinutes: Long): String {
        val safe = max(0L, totalMinutes)
        val hours = safe / 60L
        val mins = safe % 60L
        return when {
            hours == 0L -> "$mins мин"
            mins == 0L -> "$hours ч"
            else -> "$hours ч ${mins.toString().padStart(2, '0')} мин"
        }
    }

    fun formatWeekdayDateRu(date: LocalDate): String {
        val dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, RU_LOCALE)
            .replace(".", "")
            .replaceFirstChar { it.titlecase(RU_LOCALE) }
        val monthShort = formatMonthShortRu(date.monthValue)
        return "$dayShort, ${date.dayOfMonth} $monthShort"
    }

    fun formatShortDateRu(date: LocalDate): String {
        return "${date.dayOfMonth} ${formatMonthShortRu(date.monthValue)}"
    }

    private fun formatMonthShortRu(month: Int): String = when (month) {
        1 -> "янв"
        2 -> "фев"
        3 -> "мар"
        4 -> "апр"
        5 -> "мая"
        6 -> "июн"
        7 -> "июл"
        8 -> "авг"
        9 -> "сен"
        10 -> "окт"
        11 -> "ноя"
        12 -> "дек"
        else -> ""
    }

    fun computeRelativeSyncLabel(lastSyncedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (lastSyncedAtMillis <= 0L) return "Ещё не обновлялось"
        val diffMin = max(0L, (nowMillis - lastSyncedAtMillis) / 60_000L)
        return when {
            diffMin < 1L -> "Только что"
            diffMin < 60L -> "$diffMin мин назад"
            diffMin < 24L * 60L -> {
                val hours = diffMin / 60L
                val word = when {
                    hours % 100L in 11L..14L -> "часов"
                    hours % 10L == 1L -> "час"
                    hours % 10L in 2L..4L -> "часа"
                    else -> "часов"
                }
                "$hours $word назад"
            }
            else -> {
                val date = Instant.ofEpochMilli(lastSyncedAtMillis).atZone(MOSCOW_ZONE)
                "Обновлено ${date.dayOfMonth} ${formatMonthShortRu(date.monthValue)} в ${
                    date.hour.toString().padStart(2, '0')
                }:${date.minute.toString().padStart(2, '0')}"
            }
        }
    }

    fun weekDaysOf(anchor: LocalDate): List<LocalDate> {
        val daysFromMonday = ChronoUnit.DAYS.between(anchor.with(java.time.DayOfWeek.MONDAY), anchor).toInt()
        val monday = anchor.minusDays(daysFromMonday.toLong())
        return (0..6).map { monday.plusDays(it.toLong()) }
    }

    fun computeTeacherWorkload(
        lessons: List<LessonEntity>,
        anchorDate: LocalDate
    ): TeacherWorkloadSummary {
        val todayIso = anchorDate.toString()
        val weekIsoSet = weekDaysOf(anchorDate).map { it.toString() }.toSet()

        val allSlots = lessons.map { it.dateIso to it.startTime }.toSet()
        val todaySlots = lessons.asSequence()
            .filter { it.dateIso == todayIso }
            .map { it.dateIso to it.startTime }
            .toSet()
        val weekSlots = lessons.asSequence()
            .filter { it.dateIso in weekIsoSet }
            .map { it.dateIso to it.startTime }
            .toSet()
        val uniqueGroups = lessons.asSequence()
            .map { it.groupName.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        return TeacherWorkloadSummary(
            todayPairs = todaySlots.size,
            weekPairs = weekSlots.size,
            uniqueGroupsCount = uniqueGroups.size,
            totalSemesterPairs = allSlots.size
        )
    }

    private fun computeNextRefreshMillis(
        ongoing: LessonSlot?,
        nextFuture: LessonSlot?,
        nowMillis: Long,
        today: LocalDate,
        zoneId: ZoneId
    ): Long {
        val candidate = when {
            ongoing != null -> min(nowMillis + FIVE_MIN_MS, ongoing.endEpochMillis)
            nextFuture != null && nextFuture.startEpochMillis - nowMillis <= TWO_HOURS_MS -> {
                min(nowMillis + FIVE_MIN_MS, nextFuture.startEpochMillis)
            }
            nextFuture != null && nextFuture.date == today -> {
                max(nowMillis + FIVE_MIN_MS, nextFuture.startEpochMillis - TWO_HOURS_MS)
            }
            else -> {
                val nextMidnight = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                min(nextMidnight, nowMillis + SIX_HOURS_MS)
            }
        }
        return max(candidate, nowMillis + MIN_ALARM_DELAY_MS)
    }
}
