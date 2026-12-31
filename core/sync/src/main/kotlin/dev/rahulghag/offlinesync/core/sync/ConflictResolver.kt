package dev.rahulghag.offlinesync.core.sync

import dev.rahulghag.offlinesync.core.database.LocalChange
import dev.rahulghag.offlinesync.core.database.ReadingItemEntity
import dev.rahulghag.offlinesync.core.network.RemoteItem

/**
 * Decides what happens when a push meets a record the server has changed since this device's base version. Called
 * with the row as it was pushed, what the user changed since the last acknowledged push, and the server's copy.
 */
fun interface ConflictResolver {

    fun resolve(local: ReadingItemEntity, changes: Set<LocalChange>, server: RemoteItem): Resolution

    companion object {
        /**
         * Pushes the local row again on top of the server's version. Never loses this device's edits, and is what a
         * lost response needs (the "conflict" is with this device's own earlier write), but it overwrites fields
         * another device changed and this one didn't. Replaced by a per-field merge next.
         */
        val LocalWins = ConflictResolver { local, _, _ -> Resolution.Push(local) }
    }
}

sealed interface Resolution {
    /** Keep the server's record and drop the queued change. */
    data object TakeServer : Resolution

    /** Push [item] based on the server's current version. A tombstone pushes a delete. */
    data class Push(val item: ReadingItemEntity) : Resolution
}
