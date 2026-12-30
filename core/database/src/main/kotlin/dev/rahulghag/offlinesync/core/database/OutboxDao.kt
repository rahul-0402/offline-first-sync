package dev.rahulghag.offlinesync.core.database

import androidx.room.Dao
import androidx.room.Query

/** The sync side of the outbox. Entries are only ever added by [ReadingItemDao]'s local writes. */
@Dao
interface OutboxDao {

    @Query("SELECT * FROM outbox ORDER BY seq")
    suspend fun entries(): List<OutboxEntry>

    /** What the next sync has to push, one entry per item, oldest first. */
    suspend fun pendingChanges(): List<PendingChange> = entries().coalesce()

    /**
     * Drops [itemId]'s entries up to [upToSeq] once the push that covered them is acknowledged. Entries queued while
     * the push was in flight have a higher seq, so they stay and go out on the next run.
     */
    @Query("DELETE FROM outbox WHERE item_id = :itemId AND seq <= :upToSeq")
    suspend fun remove(itemId: String, upToSeq: Long): Int
}
