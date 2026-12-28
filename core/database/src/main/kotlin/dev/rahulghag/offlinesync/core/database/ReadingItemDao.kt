package dev.rahulghag.offlinesync.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingItemDao {

    /** What the list screen shows. Tombstones never reach the UI. */
    @Query("SELECT * FROM reading_items WHERE deleted_at IS NULL ORDER BY updated_at DESC, id")
    fun observeVisible(): Flow<List<ReadingItemEntity>>

    @Query("SELECT * FROM reading_items WHERE id = :id AND deleted_at IS NULL")
    fun observeVisible(id: String): Flow<ReadingItemEntity?>

    /** Includes tombstones: sync needs to know an item was deleted, not just that it's missing. */
    @Query("SELECT * FROM reading_items WHERE id = :id")
    suspend fun get(id: String): ReadingItemEntity?

    @Upsert
    suspend fun upsert(item: ReadingItemEntity)

    /**
     * Returns the number of rows changed. Setting the value it already has is not a change, so it doesn't queue a
     * pointless push.
     */
    @Query(
        """
        UPDATE reading_items SET is_read = :isRead, updated_at = :now, sync_status = 'PENDING'
        WHERE id = :id AND deleted_at IS NULL AND is_read != :isRead
        """,
    )
    suspend fun setRead(id: String, isRead: Boolean, now: Long): Int

    /**
     * Turns the row into a tombstone instead of removing it, so the delete can still be pushed.
     * Returns the number of rows changed: 0 when the item is unknown or already deleted.
     */
    @Query(
        """
        UPDATE reading_items SET deleted_at = :now, updated_at = :now, sync_status = 'PENDING'
        WHERE id = :id AND deleted_at IS NULL
        """,
    )
    suspend fun markDeleted(id: String, now: Long): Int

    /** Local changes waiting to be pushed, oldest first, tombstones included. */
    @Query("SELECT * FROM reading_items WHERE sync_status = 'PENDING' ORDER BY updated_at, id")
    suspend fun pending(): List<ReadingItemEntity>

    /**
     * Marks a pushed row as synced, but only if it hasn't been edited since [pushedUpdatedAt] was read.
     * An edit made while the push was in flight stays pending and goes out on the next run.
     */
    @Query("UPDATE reading_items SET sync_status = 'SYNCED' WHERE id = :id AND updated_at = :pushedUpdatedAt")
    suspend fun markSynced(id: String, pushedUpdatedAt: Long): Int

    /** Tombstones the server has acknowledged have done their job. */
    @Query("DELETE FROM reading_items WHERE deleted_at IS NOT NULL AND sync_status = 'SYNCED'")
    suspend fun purgeSyncedTombstones(): Int
}
