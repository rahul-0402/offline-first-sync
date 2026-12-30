package dev.rahulghag.offlinesync.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OutboxDaoTest {

    private lateinit var db: ReadingListDatabase
    private lateinit var items: ReadingItemDao
    private lateinit var outbox: OutboxDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReadingListDatabase::class.java)
            .build()
        items = db.readingItemDao()
        outbox = db.outboxDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `each local write queues what it changed`() = runTest {
        items.insertLocal(entity("a", updatedAt = 1))
        items.setReadLocal("a", isRead = true, now = 2)
        items.deleteLocal("a", now = 3)

        assertEquals(
            listOf(LocalChange.CREATED, LocalChange.READ_CHANGED, LocalChange.DELETED),
            outbox.entries().map { it.change },
        )
        assertEquals(listOf(1L, 2L, 3L), outbox.entries().map { it.queuedAt })
    }

    @Test
    fun `writes to deleted or unknown items queue nothing`() = runTest {
        items.insertLocal(entity("a", updatedAt = 1))
        items.deleteLocal("a", now = 2)

        assertFalse(items.setReadLocal("a", isRead = true, now = 3))
        assertFalse(items.deleteLocal("a", now = 4))
        assertFalse(items.setReadLocal("missing", isRead = true, now = 5))
        assertFalse(items.deleteLocal("missing", now = 6))

        assertEquals(2, outbox.entries().size)
    }

    @Test
    fun `setting the read flag it already has queues nothing`() = runTest {
        items.insertLocal(entity("a", updatedAt = 1))

        assertFalse(items.setReadLocal("a", isRead = false, now = 2))
        assertTrue(items.setReadLocal("a", isRead = true, now = 3))

        assertEquals(listOf(LocalChange.CREATED, LocalChange.READ_CHANGED), outbox.entries().map { it.change })
    }

    @Test
    fun `pending changes are one per item, oldest first`() = runTest {
        items.insertLocal(entity("a", updatedAt = 1))
        items.insertLocal(entity("b", updatedAt = 2))
        items.setReadLocal("a", isRead = true, now = 3)

        val pending = outbox.pendingChanges()

        assertEquals(listOf("a", "b"), pending.map { it.itemId })
        assertEquals(setOf(LocalChange.CREATED, LocalChange.READ_CHANGED), pending.first().changes)
    }

    @Test
    fun `entries queued while a push was in flight survive its acknowledgement`() = runTest {
        items.insertLocal(entity("a", updatedAt = 1))
        val pushed = outbox.pendingChanges().single()
        items.setReadLocal("a", isRead = true, now = 2)

        assertEquals(1, outbox.remove("a", upToSeq = pushed.lastSeq))

        assertEquals(listOf(LocalChange.READ_CHANGED), outbox.entries().map { it.change })
    }

    @Test
    fun `acknowledging one item leaves the others queued`() = runTest {
        items.insertLocal(entity("a", updatedAt = 1))
        items.insertLocal(entity("b", updatedAt = 2))

        outbox.remove("a", upToSeq = Long.MAX_VALUE)

        assertEquals(listOf("b"), outbox.pendingChanges().map { it.itemId })
    }

    @Test
    fun `seq is never reused after the newest entry is removed`() = runTest {
        items.insertLocal(entity("a", updatedAt = 1))
        val removed = outbox.entries().single().seq
        outbox.remove("a", upToSeq = removed)

        items.setReadLocal("a", isRead = true, now = 2)

        // Reusing the seq would let a stale acknowledgement for `removed` delete this newer entry.
        assertTrue(outbox.entries().single().seq > removed)
    }

    private fun entity(id: String, updatedAt: Long) = ReadingItemEntity(
        id = id,
        url = "https://example.com/$id",
        title = "Title $id",
        note = "",
        isRead = false,
        updatedAt = updatedAt,
        syncStatus = SyncStatus.PENDING,
    )
}
