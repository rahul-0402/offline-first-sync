package dev.rahulghag.offlinesync.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Where the last pull stopped: the server version up to which every change has been applied locally. A single row,
 * written in the same transaction as the page it covers, so a crash can't store a cursor for changes that were lost.
 */
@Entity(tableName = "sync_cursor")
data class SyncCursor(@PrimaryKey val id: Int = SINGLE_ROW, val cursor: Long) {
    internal companion object {
        const val SINGLE_ROW = 0
    }
}
