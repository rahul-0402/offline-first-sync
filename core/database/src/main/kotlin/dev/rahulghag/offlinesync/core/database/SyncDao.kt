package dev.rahulghag.offlinesync.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * The writes sync makes. None of them queue anything: they record what the server holds, not what the user did.
 *
 * Each public write is one transaction, so a crash between "the server answered" and "Room recorded it" can only
 * lose the answer, never half-apply it. A lost answer is safe to repeat: pushes name a base version and pulls start
 * from the stored cursor.
 */
@Dao
interface SyncDao {

    @Query("SELECT cursor FROM sync_cursor WHERE id = 0")
    suspend fun cursor(): Long?

    /**
     * Applies one pulled page and moves the cursor past it. Rows with changes still queued are left alone: the next
     * push names a base the server has moved past, comes back as a conflict, and the change is resolved there.
     * Records this device already has at that version or later (usually its own pushes coming back) are skipped.
     *
     * Returns how many records changed a row.
     */
    @Transaction
    suspend fun applyPulled(records: List<ServerRecord>, cursor: Long, now: Long): Int {
        var applied = 0
        for (record in records) {
            val local = item(record.id)
            val skip = when {
                local == null -> record.deleted
                else -> local.syncStatus == SyncStatus.PENDING || local.serverVersion >= record.version
            }
            if (skip) continue
            write(record, updatedAt = now)
            applied++
        }
        saveCursor(SyncCursor(cursor = cursor))
        return applied
    }

    /**
     * Records the server's answer to a push of [itemId]'s queue up to [upToSeq]: the accepted record, or the server's
     * own copy when a conflict was resolved in its favour.
     *
     * If the user changed the item again while the push was in flight, those entries are still queued, so the row
     * keeps the fields the user can edit and takes the rest, with the new base version, from the server. The next
     * push sends the row whole; without this it would send back the values a conflict merge just replaced.
     */
    @Transaction
    suspend fun acknowledge(itemId: String, upToSeq: Long, record: ServerRecord) {
        removeQueued(itemId, upToSeq)
        val local = item(itemId)
        if (queuedCount(itemId) > 0) {
            takeServerFields(itemId, record.url, record.title, record.note, record.version)
        } else {
            // Keeps the row where it is in the list: the acknowledged values are this device's own edit.
            write(record, updatedAt = local?.updatedAt ?: 0)
        }
    }

    /**
     * The server has no such record and the local one is a tombstone: the delete is done, either way. Rows with
     * changes queued since are left for the next push.
     */
    @Transaction
    suspend fun forgetDeleted(itemId: String, upToSeq: Long) {
        removeQueued(itemId, upToSeq)
        if (queuedCount(itemId) == 0) deleteItem(itemId)
    }

    private suspend fun write(record: ServerRecord, updatedAt: Long) {
        if (record.deleted) {
            deleteItem(record.id)
        } else {
            upsertItem(record.toSyncedEntity(updatedAt))
        }
    }

    @Query("SELECT * FROM reading_items WHERE id = :id")
    suspend fun item(id: String): ReadingItemEntity?

    @Upsert
    suspend fun upsertItem(item: ReadingItemEntity)

    @Query("DELETE FROM reading_items WHERE id = :id")
    suspend fun deleteItem(id: String)

    /** Only `is_read` and deletion are edited on the device; every other field follows the server. */
    @Query(
        "UPDATE reading_items SET url = :url, title = :title, note = :note, server_version = :version WHERE id = :id",
    )
    suspend fun takeServerFields(id: String, url: String, title: String, note: String, version: Long)

    @Upsert
    suspend fun saveCursor(cursor: SyncCursor)

    @Query("DELETE FROM outbox WHERE item_id = :itemId AND seq <= :upToSeq")
    suspend fun removeQueued(itemId: String, upToSeq: Long)

    @Query("SELECT COUNT(*) FROM outbox WHERE item_id = :itemId")
    suspend fun queuedCount(itemId: String): Int
}

internal fun ServerRecord.toSyncedEntity(updatedAt: Long) = ReadingItemEntity(
    id = id,
    url = url,
    title = title,
    note = note,
    isRead = isRead,
    updatedAt = updatedAt,
    syncStatus = SyncStatus.SYNCED,
    deletedAt = null,
    serverVersion = version,
)
