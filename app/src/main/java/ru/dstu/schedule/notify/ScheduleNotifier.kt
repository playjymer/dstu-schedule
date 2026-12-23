package ru.dstu.schedule.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.dstu.schedule.MainActivity
import ru.dstu.schedule.R
import ru.dstu.schedule.domain.ScheduleChange

object ScheduleNotifier {

    const val CHANNEL_ID = "dstu_schedule_changes"
    private const val NOTIFICATION_ID = 52001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Изменения в расписании",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Уведомления о заменах, переносах, новых и отменённых парах вашей группы"
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyChanges(
        context: Context,
        groupName: String,
        changes: List<ScheduleChange>
    ) {
        if (changes.isEmpty()) return
        if (!hasNotificationPermission(context)) return

        val managerCompat = NotificationManagerCompat.from(context)
        if (!managerCompat.areNotificationsEnabled()) return

        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (changes.size == 1) {
            "Изменение в расписании ($groupName)"
        } else {
            "Изменения в расписании ($groupName): ${changes.size}"
        }

        val inbox = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)
        changes.take(5).forEach { inbox.addLine(it.summaryLine) }
        if (changes.size > 5) {
            inbox.setSummaryText("+ ещё ${changes.size - 5}")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_schedule)
            .setContentTitle(title)
            .setContentText(changes.first().summaryLine)
            .setStyle(inbox)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            managerCompat.notify(NOTIFICATION_ID, notification)
        }
    }
}
