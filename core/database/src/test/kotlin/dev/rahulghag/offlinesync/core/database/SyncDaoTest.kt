package dev.rahulghag.offlinesync.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncDaoTest {

    private lateinit var db: ReadingListDatabase
    private lateinit var items: ReadingItemDao
    private lateinit var sync: SyncDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReadingListDatabase::class.java)
            .build()
        items = db.readingItemDao()
        sync = db.syncDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `pulled records become synced rows and the cursor moves with them`() = runTest {
        val applied = sync.applyPulled(listOf(record("a", version = 3)), cursor = 3, now = 50)

        assertEquals(1, applied)
        assertEquals(3L, sync.cursor())
        val row = items.get("a")!!
        assertEquals(SyncStatus.SYNCED, row.syncStatus)
        assertEquals(3L, row.serverVersion)
        assertEquals(50L, row.updatedAt)
    }

    @Test
    fun `pull leaves rows with queued changes alone`() = runTest {
        items.insertLocal(pending("a"))

        sync.applyPulled(listOf(record("a", version = 4, title = "Theirs")), cursor = 4, now = 50)

        assertEquals("Mine", items.get("a")!!.title)
        assertEquals(4L, sync.cursor())
    }

    @Test
    fun `pull skips versions this device already has`() = runTest {
        sync.applyPulled(listOf(record("a", version = 5, title = "New")), cursor = 5, now = 50)

        val applied = sync.applyPulled(listOf(record("a", version = 4, title = "Old")), cursor = 5, now = 60)

        assertEquals(0, applied)
        assertEquals("New", items.get("a")!!.title)
    }

    @Test
    fun `pulled deletes remove the row`() = runTest {
        sync.applyPulled(listOf(record("a", version = 1)), cursor = 1, now = 50)

        sync.applyPulled(listOf(record("a", version = 2, deleted = true)), cursor = 2, now = 60)

        assertNull(items.get("a"))
    }

    @Test
    fun `acknowledged push marks the row synced at the new version`() = runTest {
        items.insertLocal(pending("a", updatedAt = 7))
        val seq = db.outboxDao().pendingChanges().single().lastSeq

        sync.acknowledge("a", seq, record("a", version = 9, title = "Mine"))

        val row = items.get("a")!!
        assertEquals(SyncStatus.SYNCED, row.syncStatus)
        assertEquals(9L, row.serverVersion)
        assertEquals(7L, row.updatedAt)
        assertEquals(emptyList<OutboxEntry>(), db.outboxDao().entries())
    }

    @Test
    fun `edit made during the push stays pending with the new base version`() = runTest {
        items.insertLocal(pending("a"))
        val pushedUpTo = db.outboxDao().pendingChanges().single().lastSeq
        items.setReadLocal("a", isRead = true, now = 8)

        sync.acknowledge("a", pushedUpTo, record("a", version = 9, title = "Mine"))

        val row = items.get("a")!!
        assertEquals(SyncStatus.PENDING, row.syncStatus)
        assertEquals(true, row.isRead)
        assertEquals(9L, row.serverVersion)
        assertEquals(setOf(LocalChange.READ_CHANGED), db.outboxDao().pendingChanges().single().changes)
    }

    @Test
    fun `edit made during the push keeps its read flag but takes the server's title`() = runTest {
        items.insertLocal(pending("a"))
        val pushedUpTo = db.outboxDao().pendingChanges().single().lastSeq
        items.setReadLocal("a", isRead = true, now = 8)

        sync.acknowledge("a", pushedUpTo, record("a", version = 9, title = "Theirs"))

        val row = items.get("a")!!
        assertEquals("Theirs", row.title)
        assertEquals(true, row.isRead)
        assertEquals(SyncStatus.PENDING, row.syncStatus)
    }

    @Test
    fun `acknowledged delete removes the tombstone`() = runTest {
        items.insertLocal(pending("a"))
        items.deleteLocal("a", now = 8)
        val seq = db.outboxDao().pendingChanges().single().lastSeq

        sync.acknowledge("a", seq, record("a", version = 9, deleted = true))

        assertNull(items.get("a"))
        assertEquals(emptyList<OutboxEntry>(), db.outboxDao().entries())
    }

    @Test
    fun `forgetting a delete the server never had removes the tombstone`() = runTest {
        items.insertLocal(pending("a"))
        items.deleteLocal("a", now = 8)

        sync.forgetDeleted("a", db.outboxDao().pendingChanges().single().lastSeq)

        assertNull(items.get("a"))
    }

    private fun pending(id: String, updatedAt: Long = 1) = ReadingItemEntity(
        id = id,
        url = "https://example.com/$id",
        title = "Mine",
        note = "",
        isRead = false,
        updatedAt = updatedAt,
        syncStatus = SyncStatus.PENDING,
    )

    private fun record(id: String, version: Long, title: String = "Title $id", deleted: Boolean = false) = ServerRecord(
        id = id,
        url = "https://example.com/$id",
        title = title,
        note = "",
        isRead = false,
        version = version,
        deleted = deleted,
    )
}
