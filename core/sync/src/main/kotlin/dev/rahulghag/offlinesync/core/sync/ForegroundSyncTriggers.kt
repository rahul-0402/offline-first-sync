package dev.rahulghag.offlinesync.core.sync

import dev.rahulghag.offlinesync.core.model.SyncTrigger
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

/**
 * The triggers that only matter while someone is looking: the app coming to the foreground, and the network coming
 * back while it is there. Meant to run for as long as the app is started, and be cancelled when it stops.
 *
 * In the background nothing is watched. A request already queued waits on WorkManager's network constraint, and
 * remote changes can wait for the next time the app opens.
 */
class ForegroundSyncTriggers(private val sync: SyncTrigger, private val network: NetworkMonitor) {

    suspend fun run() {
        sync.syncNow()
        network.isOnline()
            .distinctUntilChanged()
            // The first value is the state on arrival, already covered by the sync above.
            .drop(1)
            .filter { online -> online }
            .collect { sync.syncNow() }
    }
}
