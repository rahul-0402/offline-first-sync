package dev.rahulghag.offlinesync.core.model

import kotlinx.coroutines.flow.Flow

/**
 * How features read and change the reading list. Implementations answer from local storage and return as soon
 * as the change is stored there; getting it to the server is sync's job, not the caller's.
 */
interface ReadingListRepository {
    fun observeItems(): Flow<List<ReadingItem>>

    /** Emits null once the item is deleted or if it never existed. */
    fun observeItem(id: ReadingItemId): Flow<ReadingItem?>

    suspend fun add(url: String, title: String = ""): ReadingItemId

    suspend fun setRead(id: ReadingItemId, isRead: Boolean)

    suspend fun delete(id: ReadingItemId)
}
