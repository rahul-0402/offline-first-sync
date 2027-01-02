package dev.rahulghag.offlinesync.core.model

import kotlinx.coroutines.flow.MutableStateFlow

/** Counts what was asked for; tests drive [isSyncing] directly. */
class FakeSyncTrigger : SyncTrigger {
    override val isSyncing = MutableStateFlow(false)

    var requested = 0
        private set

    var syncedNow = 0
        private set

    override fun requestSync() {
        requested++
    }

    override suspend fun syncNow() {
        syncedNow++
    }
}
