package dev.rahulghag.offlinesync.core.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import dev.rahulghag.offlinesync.core.database.LocalChange
import dev.rahulghag.offlinesync.core.database.ReadingListDatabase
import dev.rahulghag.offlinesync.core.database.SyncStatus
import dev.rahulghag.offlinesync.core.model.ReadingItemId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfflineFirstReadingListRepositoryTest {

    private lateinit var db: ReadingListDatabase
    private lateinit var repository: OfflineFirstReadingListRepository
    private var clock = 100L
    private var ids = 0
    private var syncRequests = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReadingListDatabase::class.java)
            .build()
        repository =
            OfflineFirstReadingListRepository(
                db.readingItemDao(),
                now = { clock++ },
                newId = { "id-${++ids}" },
                afterWrite = { syncRequests++ },
            )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `added items are stored pending and listed newest first`() = runTest {
        repository.add("https://example.com/a", "A")
        repository.add("https://example.com/b")

        assertEquals(listOf("id-2", "id-1"), repository.observeItems().first().map { it.id.value })
        assertEquals(SyncStatus.PENDING, db.readingItemDao().get("id-1")!!.syncStatus)
    }

    @Test
    fun `deleted item disappears from both list and detail`() = runTest {
        val id = repository.add("https://example.com/a")

        repository.delete(id)

        assertEquals(emptyList<Any>(), repository.observeItems().first())
        assertNull(repository.observeItem(id).first())
        assertTrue(db.readingItemDao().get(id.value)!!.isTombstone)
    }

    @Test
    fun `read flag changes reach observers`() = runTest {
        val id = repository.add("https://example.com/a")

        repository.observeItem(id).test {
            assertEquals(false, awaitItem()?.isRead)
            repository.setRead(id, isRead = true)
            assertEquals(true, awaitItem()?.isRead)
        }
    }

    @Test
    fun `sync bookkeeping alone does not re-emit the list`() = runTest {
        val id = repository.add("https://example.com/a")
        val dao = db.readingItemDao()

        repository.observeItems().test {
            awaitItem()
            dao.markSynced(id.value, pushedUpdatedAt = dao.get(id.value)!!.updatedAt)
            repository.setRead(id, isRead = true)

            // The markSynced write changed nothing the UI shows, so the next emission is the read flag.
            assertEquals(true, awaitItem().single().isRead)
        }
    }

    @Test
    fun `unknown ids are ignored`() = runTest {
        repository.setRead(ReadingItemId("missing"), isRead = true)
        repository.delete(ReadingItemId("missing"))

        assertEquals(emptyList<Any>(), repository.observeItems().first())
        assertEquals(emptyList<Any>(), db.outboxDao().entries())
    }

    @Test
    fun `every write is queued for the next sync`() = runTest {
        val kept = repository.add("https://example.com/a")
        val dropped = repository.add("https://example.com/b")
        repository.setRead(kept, isRead = true)
        repository.delete(dropped)

        val pending = db.outboxDao().pendingChanges()

        assertEquals(listOf(kept.value, dropped.value), pending.map { it.itemId })
        assertEquals(setOf(LocalChange.CREATED, LocalChange.READ_CHANGED), pending[0].changes)
        assertTrue(pending[1].neverAcknowledged)
    }

    @Test
    fun `every write asks for a sync`() = runTest {
        val id = repository.add("https://example.com/a")
        assertEquals(1, syncRequests)

        repository.setRead(id, isRead = true)
        repository.delete(id)

        assertEquals(3, syncRequests)
    }
}
