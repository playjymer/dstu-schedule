package ru.dstu.schedule

import android.app.Application
import ru.dstu.schedule.data.ScheduleRepository
import ru.dstu.schedule.data.local.AppDatabase
import ru.dstu.schedule.data.local.UserPreferencesRepository
import ru.dstu.schedule.data.remote.DstuApiClient
import ru.dstu.schedule.notify.ScheduleNotifier
import ru.dstu.schedule.worker.NetworkConnectivityMonitor
import ru.dstu.schedule.worker.SyncScheduleWorker

class AppContainer(application: Application) {
    val database: AppDatabase = AppDatabase.getInstance(application)
    val preferences: UserPreferencesRepository = UserPreferencesRepository(application)
    val apiClient: DstuApiClient = DstuApiClient()
    val repository: ScheduleRepository = ScheduleRepository(
        context = application,
        database = database,
        preferences = preferences,
        apiClient = apiClient
    )
    val connectivityMonitor: NetworkConnectivityMonitor = NetworkConnectivityMonitor(
        context = application,
        repository = repository
    )
}

class DstuScheduleApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ScheduleNotifier.ensureChannel(this)
        container.connectivityMonitor.start()
        SyncScheduleWorker.schedulePeriodic(this)
    }
}
