package dev.rahulghag.offlinesync.core.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

fun interface NetworkMonitor {
    /** Emits the current state on collection, then every change. */
    fun isOnline(): Flow<Boolean>
}

/**
 * Follows the default network. Online means validated: a network the system has confirmed reaches the internet,
 * so joining a captive-portal Wi-Fi doesn't count as the network coming back.
 */
class ConnectivityNetworkMonitor(context: Context) : NetworkMonitor {
    private val connectivity = checkNotNull(context.getSystemService(ConnectivityManager::class.java))

    override fun isOnline(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(capabilities.isValidated())
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        // The callback only fires once a default network exists, so with none there'd be no first value.
        trySend(connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.isValidated() == true)
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.conflate().distinctUntilChanged()

    private fun NetworkCapabilities.isValidated() = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
