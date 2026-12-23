package ru.dstu.schedule.worker

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.dstu.schedule.data.ScheduleRepository

class NetworkConnectivityMonitor(
    context: Context,
    private val repository: ScheduleRepository
) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    @Volatile
    private var started = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateOnlineState(hasValidatedInternet(network))
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            updateOnlineState(online)
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentConnectivity()
        }
    }

    fun start() {
        if (started) return
        started = true
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        }
    }

    private fun updateOnlineState(online: Boolean) {
        val wasOffline = !_isOnline.value
        _isOnline.value = online
        if (online && wasOffline) {
            scope.launch {
                val prefs = repository.preferences.getPrefs()
                val now = System.currentTimeMillis()
                val stale = now - prefs.lastSyncedAtMillis > ScheduleRepository.SCHEDULE_TTL_MS
                if (prefs.groupsLastSyncedAtMillis == 0L) {
                    repository.refreshGroups(force = false)
                }
                if (prefs.hasSelectedGroup && (prefs.pendingSync || stale)) {
                    repository.syncSelectedGroup(force = true)
                }
            }
        }
    }

    private fun checkCurrentConnectivity(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        return hasValidatedInternet(activeNetwork)
    }

    private fun hasValidatedInternet(network: Network): Boolean {
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
