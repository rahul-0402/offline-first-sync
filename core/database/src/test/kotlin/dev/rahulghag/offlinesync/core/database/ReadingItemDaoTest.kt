package dev.rahulghag.offlinesync.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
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
class ReadingItemDaoTest {

    private lateinit var db: ReadingListDatabase
    private lateinit var dao: ReadingItemDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReadingListDatabase::class.java)
            .build()
        dao = db.readingItemDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `visible list is newest first and hides tombstones`() = runTest {
        dao.upsert(entity("old", updatedAt = 1))
        dao.upsert(entity("new", updatedAt = 3))
        dao.upsert(entity("gone", updatedAt = 2, deletedAt = 2))

        assertEquals(listOf("new", "old"), dao.observeVisible().first().map { it.id })
    }

    @Test
    fun `delete keeps a pending tombstone that sync can still read`() = runTest {
        dao.upsert(entity("a", updatedAt = 1, syncStatus = SyncStatus.SYNCED))

        assertEquals(1, dao.markDeleted("a", now = 5))

        val row = dao.get("a")!!
        assertTrue(row.isTombstone)
        assertEquals(5L, row.updatedAt)
        assertEquals(SyncStatus.PENDING, row.syncStatus)
        assertNull(dao.observeVisible("a").first())
    }

    @Test
    fun `deleting twice does not move the tombstone's timestamp`() = runTest {
        dao.upsert(entity("a", updatedAt = 1))
        dao.markDeleted("a", now = 5)

        assertEquals(0, dao.markDeleted("a", now = 9))
        assertEquals(5L, dao.get("a")!!.deletedAt)
    }

    @Test
    fun `deleting an unknown item changes nothing`() = runTest {
        assertEquals(0, dao.markDeleted("missing", now = 5))
        assertNull(dao.get("missing"))
    }

    @Test
    fun `marking read stamps the row and queues it`() = runTest {
        dao.upsert(entity("a", updatedAt = 1, syncStatus = SyncStatus.SYNCED))

        assertEquals(1, dao.setRead("a", isRead = true, now = 6))

        val row = dao.get("a")!!
        assertTrue(row.isRead)
        assertEquals(6L, row.updatedAt)
        assertEquals(SyncStatus.PENDING, row.syncStatus)
    }

    @Test
    fun `setting the read flag it already has is not a change`() = runTest {
        dao.upsert(entity("a", updatedAt = 1, syncStatus = SyncStatus.SYNCED))

        assertEquals(0, dao.setRead("a", isRead = false, now = 6))
        assertEquals(SyncStatus.SYNCED, dao.get("a")!!.syncStatus)
    }

    @Test
    fun `pending returns local changes oldest first, tombstones included`() = runTest {
        dao.upsert(entity("synced", updatedAt = 1, syncStatus = SyncStatus.SYNCED))
        dao.upsert(entity("edited", updatedAt = 4))
        dao.upsert(entity("created", updatedAt = 2))
        dao.upsert(entity("deleted", updatedAt = 1, syncStatus = SyncStatus.SYNCED))
        dao.markDeleted("deleted", now = 3)

        assertEquals(listOf("created", "deleted", "edited"), dao.pending().map { it.id })
    }

    @Test
    fun `push acknowledgement marks the row synced`() = runTest {
        dao.upsert(entity("a", updatedAt = 4))

        assertEquals(1, dao.markSynced("a", pushedUpdatedAt = 4))
        assertEquals(SyncStatus.SYNCED, dao.get("a")!!.syncStatus)
    }

    @Test
    fun `edit made while a push was in flight stays pending`() = runTest {
        dao.upsert(entity("a", title = "first", updatedAt = 4))
        val pushed = dao.pending().single()
        dao.upsert(entity("a", title = "second", updatedAt = 7))

        assertEquals(0, dao.markSynced("a", pushedUpdatedAt = pushed.updatedAt))

        val row = dao.get("a")!!
        assertEquals(SyncStatus.PENDING, row.syncStatus)
        assertEquals("second", row.title)
    }

    @Test
    fun `only acknowledged tombstones are purged`() = runTest {
        dao.upsert(entity("acked", updatedAt = 1))
        dao.upsert(entity("unacked", updatedAt = 1))
        dao.upsert(entity("live", updatedAt = 1, syncStatus = SyncStatus.SYNCED))
        dao.markDeleted("acked", now = 2)
        dao.markDeleted("unacked", now = 2)
        dao.markSynced("acked", pushedUpdatedAt = 2)

        assertEquals(1, dao.purgeSyncedTombstones())

        assertNull(dao.get("acked"))
        assertTrue(dao.get("unacked")!!.isTombstone)
        assertEquals("live", dao.get("live")!!.id)
    }

    @Test
    fun `list observers see deletes`() = runTest {
        dao.upsert(entity("a", updatedAt = 1))

        dao.observeVisible().test {
            assertEquals(listOf("a"), awaitItem().map { it.id })
            dao.markDeleted("a", now = 2)
            assertEquals(emptyList<String>(), awaitItem().map { it.id })
        }
    }

    private fun entity(
        id: String,
        title: String = "Title $id",
        updatedAt: Long,
        syncStatus: SyncStatus = SyncStatus.PENDING,
        deletedAt: Long? = null,
    ) = ReadingItemEntity(
        id = id,
        url = "https://example.com/$id",
        title = title,
        note = "",
        isRead = false,
        updatedAt = updatedAt,
        syncStatus = syncStatus,
        deletedAt = deletedAt,
    )
}
