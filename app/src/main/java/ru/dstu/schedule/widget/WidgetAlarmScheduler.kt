package ru.dstu.schedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object WidgetAlarmScheduler {

    private const val REQUEST_CODE_TICK = 41001
    const val ACTION_WIDGET_TICK = "ru.dstu.schedule.action.WIDGET_TICK"

    fun scheduleNextUpdate(context: Context, triggerAtMillis: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(appContext, WidgetTimeTickReceiver::class.java).apply {
            action = ACTION_WIDGET_TICK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_TICK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeTrigger = maxOf(triggerAtMillis, System.currentTimeMillis() + 15_000L)
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, safeTrigger, pendingIntent)
        }.onFailure {
            runCatching {
                alarmManager.set(AlarmManager.RTC, safeTrigger, pendingIntent)
            }
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(appContext, WidgetTimeTickReceiver::class.java).apply {
            action = ACTION_WIDGET_TICK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_TICK,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
    }
}
