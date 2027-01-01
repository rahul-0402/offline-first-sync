package dev.rahulghag.offlinesync.core.sync

import dev.rahulghag.offlinesync.core.database.OutboxDao
import dev.rahulghag.offlinesync.core.database.PendingChange
import dev.rahulghag.offlinesync.core.database.ReadingItemEntity
import dev.rahulghag.offlinesync.core.database.ServerRecord
import dev.rahulghag.offlinesync.core.database.SyncDao
import dev.rahulghag.offlinesync.core.network.ApiException
import dev.rahulghag.offlinesync.core.network.ItemWrite
import dev.rahulghag.offlinesync.core.network.ReadingListApi
import dev.rahulghag.offlinesync.core.network.RemoteItem
import dev.rahulghag.offlinesync.core.network.WriteResult
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * One sync run: push the outbox, then pull changes since the stored cursor.
 *
 * Push goes first so the pull doesn't fetch, and then skip, records this device is about to overwrite. Every step
 * commits as it goes, so a run that dies halfway leaves Room consistent and the next run carries on from there.
 *
 * Plain Kotlin with no WorkManager types, so the protocol handling is tested against the fake server directly; the
 * worker only maps [SyncResult] to a WorkManager result.
 */
class SyncEngine(
    private val api: ReadingListApi,
    private val outbox: OutboxDao,
    private val sync: SyncDao,
    private val resolver: ConflictResolver = ConflictResolver.LastWriterWinsPerField,
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend fun sync(): SyncResult = try {
        val (pushed, rejected) = push()
        val pulled = pull()
        SyncResult.Synced(pushed = pushed, pulled = pulled, rejected = rejected)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        SyncResult.RetryLater(e)
    } catch (e: ApiException) {
        if (e.isRetryable) SyncResult.RetryLater(e) else SyncResult.Failed(e)
    }

    /**
     * Drains the outbox, including changes queued while this loop runs: WorkManager keeps one run at a time, so a
     * request made mid-run is dropped and this loop has to pick its changes up. A change is tried once per run;
     * one that is edited again gets a new [PendingChange.lastSeq] and counts as new.
     */
    private suspend fun push(): Pair<Int, Int> {
        val tried = mutableSetOf<Pair<String, Long>>()
        var pushed = 0
        var rejected = 0
        while (true) {
            val batch = outbox.pendingChanges().filter { (it.itemId to it.lastSeq) !in tried }
            if (batch.isEmpty()) return pushed to rejected
            for (change in batch) {
                tried += change.itemId to change.lastSeq
                if (push(change)) pushed++ else rejected++
            }
        }
    }

    /** Returns false when the server refused the change for good. */
    private suspend fun push(change: PendingChange): Boolean {
        val row = sync.item(change.itemId)
        if (row == null) {
            // Nothing left to push: the row went with an earlier acknowledgement.
            sync.removeQueued(change.itemId, change.lastSeq)
            return true
        }
        return try {
            when (val result = write(row, row.serverVersion)) {
                is WriteResult.Accepted -> sync.acknowledge(change.itemId, change.lastSeq, result.item.toRecord())
                is WriteResult.Conflict -> resolve(change, row, result.current)
            }
            true
        } catch (e: ApiException) {
            when {
                e.status == NOT_FOUND && row.isTombstone -> sync.forgetDeleted(change.itemId, change.lastSeq)
                e.status == NOT_FOUND -> recreate(change, row)
                e.isRetryable -> throw e
                else -> return false
            }
            true
        }
    }

    private suspend fun resolve(change: PendingChange, row: ReadingItemEntity, server: RemoteItem) {
        when (val resolution = resolver.resolve(row, change.changes, server)) {
            Resolution.TakeServer -> sync.acknowledge(change.itemId, change.lastSeq, server.toRecord())

            is Resolution.Push -> when (val retry = write(resolution.item, server.version)) {
                is WriteResult.Accepted -> sync.acknowledge(change.itemId, change.lastSeq, retry.item.toRecord())

                // Changed again between the two requests. Left queued; the next run resolves against the newer copy.
                is WriteResult.Conflict -> Unit
            }
        }
    }

    /**
     * The server doesn't know a record this device has pushed before. The fake server forgets everything when the
     * process dies; a real one could have restored a backup. The local row is all that's left, so it goes up as new.
     */
    private suspend fun recreate(change: PendingChange, row: ReadingItemEntity) {
        when (val result = write(row, baseVersion = 0)) {
            is WriteResult.Accepted -> sync.acknowledge(change.itemId, change.lastSeq, result.item.toRecord())
            is WriteResult.Conflict -> resolve(change, row, result.current)
        }
    }

    private suspend fun write(row: ReadingItemEntity, baseVersion: Long): WriteResult = if (row.isTombstone) {
        api.delete(row.id, baseVersion)
    } else {
        api.put(row.id, ItemWrite(row.url, row.title, row.note, row.isRead, baseVersion))
    }

    private suspend fun pull(): Int {
        var cursor = sync.cursor() ?: 0L
        var applied = 0
        do {
            val page = api.changesSince(cursor)
            applied += sync.applyPulled(page.items.map { it.toRecord() }, page.cursor, now())
            cursor = page.cursor
        } while (page.hasMore)
        return applied
    }

    private companion object {
        const val NOT_FOUND = 404
    }
}

private fun RemoteItem.toRecord() = ServerRecord(
    id = id,
    url = url,
    title = title,
    note = note,
    isRead = isRead,
    version = version,
    deleted = deleted,
)
