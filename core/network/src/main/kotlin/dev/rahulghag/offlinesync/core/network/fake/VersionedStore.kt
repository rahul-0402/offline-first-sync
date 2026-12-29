package dev.rahulghag.offlinesync.core.network.fake

import dev.rahulghag.offlinesync.core.network.ChangePage
import dev.rahulghag.offlinesync.core.network.ItemWrite
import dev.rahulghag.offlinesync.core.network.RemoteItem

/**
 * The fake server's records. One revision counter covers every record: each accepted change takes the next value
 * as the record's version, which is what makes "changes since N" a single comparison. Tombstones are never purged,
 * so a device that has been offline for any length of time still pulls every delete.
 */
internal class VersionedStore {

    private val records = HashMap<String, RemoteItem>()
    private var revision = 0L

    sealed interface Result {
        data class Stored(val item: RemoteItem) : Result

        data class Stale(val current: RemoteItem) : Result

        /** The write was based on a version of a record the server never had. */
        data object Unknown : Result
    }

    @Synchronized
    fun put(id: String, write: ItemWrite): Result {
        val current = records[id]
        stalenessOf(current, write.baseVersion)?.let { return it }
        return store(
            RemoteItem(
                id = id,
                url = write.url,
                title = write.title,
                note = write.note,
                isRead = write.isRead,
                version = 0,
            ),
        )
    }

    @Synchronized
    fun delete(id: String, baseVersion: Long): Result {
        val current = records[id] ?: return Result.Unknown
        // The same delete arriving twice (say the client retried with the tombstone's own version) changes nothing.
        if (current.deleted && current.version == baseVersion) return Result.Stored(current)
        stalenessOf(current, baseVersion)?.let { return it }
        return store(current.copy(deleted = true))
    }

    /** Applies a change without a version check, the way another device's accepted write would land. */
    @Synchronized
    fun overwrite(item: RemoteItem): RemoteItem = (store(item) as Result.Stored).item

    @Synchronized
    fun changesSince(cursor: Long, limit: Int): ChangePage {
        val changed = records.values.filter { it.version > cursor }.sortedBy { it.version }
        val page = changed.take(limit)
        val hasMore = changed.size > limit
        return ChangePage(
            items = page,
            cursor = if (hasMore) page.last().version else revision,
            hasMore = hasMore,
        )
    }

    @Synchronized
    fun snapshot(): List<RemoteItem> = records.values.sortedBy { it.version }

    private fun stalenessOf(current: RemoteItem?, baseVersion: Long): Result? = when {
        current == null -> if (baseVersion == 0L) null else Result.Unknown
        current.version != baseVersion -> Result.Stale(current)
        else -> null
    }

    private fun store(item: RemoteItem): Result {
        val stored = item.copy(version = ++revision)
        records[stored.id] = stored
        return Result.Stored(stored)
    }
}
