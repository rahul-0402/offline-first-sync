package dev.rahulghag.offlinesync.core.database

import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.core.model.ReadingItemId

fun ReadingItemEntity.toModel(): ReadingItem = ReadingItem(
    id = ReadingItemId(id),
    url = url,
    title = title,
    note = note,
    isRead = isRead,
)

/** A local create or edit: always pending, never a tombstone, stamped with the time of the edit. */
fun ReadingItem.toPendingEntity(now: Long): ReadingItemEntity = ReadingItemEntity(
    id = id.value,
    url = url,
    title = title,
    note = note,
    isRead = isRead,
    updatedAt = now,
    syncStatus = SyncStatus.PENDING,
    deletedAt = null,
)
