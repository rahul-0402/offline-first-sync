package dev.rahulghag.offlinesync.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per item the device knows about, including ones deleted locally but not yet confirmed by the server.
 *
 * Times are epoch milliseconds from the device clock. They order local edits and let sync tell whether a row
 * changed while a push was in flight; they are not trusted across devices.
 */
@Entity(tableName = "reading_items")
data class ReadingItemEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val note: String,
    @ColumnInfo(name = "is_read") val isRead: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus,
    /** Non-null makes this row a tombstone: hidden from the UI, kept until the server has seen the delete. */
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    /**
     * The server's version of this record when this device last heard about it, and the base the next push names.
     * 0 means the server has never acknowledged it.
     */
    @ColumnInfo(name = "server_version", defaultValue = "0") val serverVersion: Long = 0,
) {
    val isTombstone: Boolean get() = deletedAt != null
}

/**
 * Stored by name, so renaming a constant is a schema change. The raw names are also used in [ReadingItemDao]'s SQL.
 */
enum class SyncStatus {
    /** Matches what the server last acknowledged. */
    SYNCED,

    /** Changed locally (edited, created or deleted) and not yet acknowledged by the server. */
    PENDING,
}
