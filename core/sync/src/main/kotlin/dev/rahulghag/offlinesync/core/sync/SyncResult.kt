package dev.rahulghag.offlinesync.core.sync

/** How one sync run ended. The worker maps it to WorkManager's success, retry or failure. */
sealed interface SyncResult {
    /**
     * Every queued change was attempted and the pull reached the server's latest cursor. [rejected] counts changes
     * the server refused for good; they stay queued, and the per-item failed state in the UI comes later.
     */
    data class Synced(val pushed: Int, val pulled: Int, val rejected: Int) : SyncResult

    /** The network or the server failed in a way that can pass. Whatever was done before it is kept. */
    data class RetryLater(val cause: Exception) : SyncResult

    /** A response this client can't handle: retrying would get the same answer. */
    data class Failed(val cause: Exception) : SyncResult
}
