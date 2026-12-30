package dev.rahulghag.offlinesync.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One local change waiting to reach the server. Written in the same transaction as the row change it describes, so
 * a change can't be stored without being queued, or queued without being stored.
 *
 * The entry records what changed, not the values: the push sends the row as it is when the push runs. Several
 * edits to one item between syncs therefore go out as one request (see [coalesce]).
 */
@Entity(tableName = "outbox", indices = [Index("item_id")])
data class OutboxEntry(
    /**
     * Queue order. Room declares it AUTOINCREMENT, so SQLite never hands out a value twice, even after the highest
     * entry is removed. The drain relies on that: it removes entries up to the seq it pushed, and anything queued
     * while the push was in flight has a higher seq and stays.
     */
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    @ColumnInfo(name = "item_id") val itemId: String,
    val change: LocalChange,
    /** Device time of the change, for diagnostics. Ordering comes from [seq], which a clock change can't reorder. */
    @ColumnInfo(name = "queued_at") val queuedAt: Long,
)

/**
 * What a local write touched. Conflict resolution needs this: a field the user didn't change locally should take
 * the server's value, whatever the timestamps say.
 *
 * Stored by name, like [SyncStatus], so renaming a constant is a schema change.
 */
enum class LocalChange {
    /** A new item. Every field is the user's. */
    CREATED,

    /** Only `is_read` changed. */
    READ_CHANGED,

    /** The item was deleted; the row is now a tombstone. */
    DELETED,
}
