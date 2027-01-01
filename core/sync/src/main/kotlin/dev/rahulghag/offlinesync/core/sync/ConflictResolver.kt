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
         * Last writer wins, per field, where "last" means last to reach the server. See ADR 0007.
         *
         * - A field this device changed takes the local value: the server already holds the other write, so this one
         *   is the later of the two.
         * - Every other field takes the server's value, whatever the timestamps say.
         * - A delete from either side wins over an edit. A local delete is pushed; an edit to a record deleted
         *   elsewhere is dropped rather than bringing the record back.
         *
         * [LocalChange.CREATED] claims no fields. A create that conflicts has already landed (its response was lost),
         * so any difference from the server's copy is a later edit from another device.
         */
        val LastWriterWinsPerField = ConflictResolver { local, changes, server ->
            when {
                server.deleted -> Resolution.TakeServer

                local.isTombstone -> Resolution.Push(local)

                else -> {
                    val merged = local.copy(
                        url = server.url,
                        title = server.title,
                        note = server.note,
                        isRead = if (LocalChange.READ_CHANGED in changes) local.isRead else server.isRead,
                    )
                    // Nothing of this device's survives the merge, so a write would only bump the version.
                    if (merged.sameFieldsAs(server)) Resolution.TakeServer else Resolution.Push(merged)
                }
            }
        }
    }
}

sealed interface Resolution {
    /** Keep the server's record and drop the queued change. */
    data object TakeServer : Resolution

    /** Push [item] based on the server's current version. A tombstone pushes a delete. */
    data class Push(val item: ReadingItemEntity) : Resolution
}

private fun ReadingItemEntity.sameFieldsAs(server: RemoteItem) =
    url == server.url && title == server.title && note == server.note && isRead == server.isRead
