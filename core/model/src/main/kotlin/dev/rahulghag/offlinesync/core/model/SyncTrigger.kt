package dev.rahulghag.offlinesync.core.model

import kotlinx.coroutines.flow.Flow

/** How features ask for a sync and see one running, without knowing that WorkManager is behind it. */
interface SyncTrigger {
    /** True while a run is in progress. False while one waits for the network or for its backoff. */
    val isSyncing: Flow<Boolean>

    /** Something changed locally. Joins a run that is already queued or running. */
    fun requestSync()

    /**
     * Someone is waiting on the result: the user pulled to refresh, the app came to the foreground, or the network
     * came back. A request still waiting out its backoff is replaced so it runs now.
     */
    suspend fun syncNow()
}
