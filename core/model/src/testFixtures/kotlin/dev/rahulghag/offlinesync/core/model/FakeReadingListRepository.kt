package dev.rahulghag.offlinesync.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory repository for feature tests. Same contract as the Room one, without the database. */
class FakeReadingListRepository(initial: List<ReadingItem> = emptyList()) : ReadingListRepository {
    private val items = MutableStateFlow(initial)
    private var nextId = 1

    val current: List<ReadingItem> get() = items.value

    override fun observeItems(): Flow<List<ReadingItem>> = items

    override fun observeItem(id: ReadingItemId): Flow<ReadingItem?> = items.map { all ->
        all.firstOrNull { it.id == id }
    }

    override suspend fun add(url: String, title: String): ReadingItemId {
        val id = ReadingItemId("fake-${nextId++}")
        items.update { listOf(ReadingItem(id = id, url = url, title = title)) + it }
        return id
    }

    override suspend fun setRead(id: ReadingItemId, isRead: Boolean) {
        items.update { all -> all.map { if (it.id == id) it.copy(isRead = isRead) else it } }
    }

    override suspend fun delete(id: ReadingItemId) {
        items.update { all -> all.filterNot { it.id == id } }
    }
}
