package dev.rahulghag.offlinesync.core.sync

import dev.rahulghag.offlinesync.core.database.ReadingItemDao
import dev.rahulghag.offlinesync.core.database.toModel
import dev.rahulghag.offlinesync.core.database.toPendingEntity
import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.core.model.ReadingItemId
import dev.rahulghag.offlinesync.core.model.ReadingListRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Reads and writes go to Room only. Every write marks its row pending and queues an outbox entry in the same
 * transaction, then [afterWrite] asks for a sync. The caller never waits on it.
 *
 * Room re-runs a query whenever its table changes, including sync bookkeeping the UI can't see (a row going from
 * pending to synced). [distinctUntilChanged] on the mapped models keeps those from reaching the screens.
 */
class OfflineFirstReadingListRepository(
    private val dao: ReadingItemDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val afterWrite: () -> Unit = {},
) : ReadingListRepository {

    override fun observeItems(): Flow<List<ReadingItem>> =
        dao.observeVisible().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override fun observeItem(id: ReadingItemId): Flow<ReadingItem?> =
        dao.observeVisible(id.value).map { it?.toModel() }.distinctUntilChanged()

    override suspend fun add(url: String, title: String): ReadingItemId {
        val item = ReadingItem(id = ReadingItemId(newId()), url = url, title = title)
        dao.insertLocal(item.toPendingEntity(now()))
        afterWrite()
        return item.id
    }

    override suspend fun setRead(id: ReadingItemId, isRead: Boolean) {
        dao.setReadLocal(id.value, isRead, now())
        afterWrite()
    }

    override suspend fun delete(id: ReadingItemId) {
        dao.deleteLocal(id.value, now())
        afterWrite()
    }
}
