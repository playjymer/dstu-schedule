package ru.dstu.schedule.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ru.dstu.schedule.DstuScheduleApp
import ru.dstu.schedule.data.SyncResult
import ru.dstu.schedule.widget.WidgetUpdater
import java.util.concurrent.TimeUnit

class SyncScheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DstuScheduleApp ?: return Result.failure()
        val repository = app.container.repository

        // Periodically refresh directories too if stale.
        repository.refreshGroups(force = false)
        repository.refreshTeachers(force = false)

        return when (repository.syncSelectedGroup(force = true)) {
            is SyncResult.Success, SyncResult.Skipped -> {
                WidgetUpdater.updateAllWidgets(applicationContext)
                Result.success()
            }
            is SyncResult.Error -> {
                WidgetUpdater.updateAllWidgets(applicationContext)
                if (runAttemptCount < 4) Result.retry() else Result.failure()
            }
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "dstu_periodic_schedule_sync"
        private const val CONNECTED_WORK_NAME = "dstu_connected_schedule_sync"

        private val connectedConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncScheduleWorker>(
                2, TimeUnit.HOURS,
                30, TimeUnit.MINUTES
            )
                .setConstraints(connectedConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueWhenConnected(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncScheduleWorker>()
                .setConstraints(connectedConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                CONNECTED_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun enqueueImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncScheduleWorker>()
                .setConstraints(connectedConstraints)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                CONNECTED_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
