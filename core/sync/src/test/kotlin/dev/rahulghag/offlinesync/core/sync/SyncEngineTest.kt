package dev.rahulghag.offlinesync.core.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.rahulghag.offlinesync.core.database.ReadingItemEntity
import dev.rahulghag.offlinesync.core.database.ReadingListDatabase
import dev.rahulghag.offlinesync.core.database.SyncStatus
import dev.rahulghag.offlinesync.core.network.KtorReadingListApi
import dev.rahulghag.offlinesync.core.network.RemoteItem
import dev.rahulghag.offlinesync.core.network.fake.FakeReadingListServer
import dev.rahulghag.offlinesync.core.network.fake.NetworkConditions
import dev.rahulghag.offlinesync.core.network.readingListHttpClient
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
class SyncEngineTest {

    private lateinit var db: ReadingListDatabase
    private var server = FakeReadingListServer()
    private var clock = 100L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReadingListDatabase::class.java)
            .build()
    }

    @After
    fun tearDown() = db.close()

    private fun engine(resolver: ConflictResolver = ConflictResolver.LocalWins) = SyncEngine(
        api = KtorReadingListApi(readingListHttpClient(server.engine, FakeReadingListServer.BASE_URL)),
        outbox = db.outboxDao(),
        sync = db.syncDao(),
        resolver = resolver,
        now = { clock++ },
    )

    private val items get() = db.readingItemDao()

    @Test
    fun `local create is pushed and the row is synced at the server's version`() = runTest {
        items.insertLocal(local("a"))

        val result = engine().sync()

        assertEquals(SyncResult.Synced(pushed = 1, pulled = 0, rejected = 0), result)
        val stored = server.records().single()
        val row = items.get("a")!!
        assertEquals(SyncStatus.SYNCED, row.syncStatus)
        assertEquals(stored.version, row.serverVersion)
        assertEquals(emptyList<Any>(), db.outboxDao().entries())
    }

    @Test
    fun `changes from other devices are pulled and the next run starts after them`() = runTest {
        server.editFromAnotherDevice(remote("a"))
        server.editFromAnotherDevice(remote("b"))

        assertEquals(2, (engine().sync() as SyncResult.Synced).pulled)
        assertEquals(0, (engine().sync() as SyncResult.Synced).pulled)
        assertEquals(setOf("a", "b"), setOf(items.get("a")?.id, items.get("b")?.id))
    }

    @Test
    fun `pull follows pages until the server has no more`() = runTest {
        repeat(250) { server.editFromAnotherDevice(remote("item-$it")) }

        val result = engine().sync() as SyncResult.Synced

        assertEquals(250, result.pulled)
        assertEquals(250L, db.syncDao().cursor())
    }

    @Test
    fun `lost response on a create is resolved without a duplicate`() = runTest {
        items.insertLocal(local("a"))
        server.conditions = NetworkConditions(lostResponseRate = 1.0)

        assertTrue(engine().sync() is SyncResult.RetryLater)
        assertEquals(SyncStatus.PENDING, items.get("a")!!.syncStatus)

        server.conditions = NetworkConditions()
        engine().sync()

        val stored = server.records().single()
        assertEquals("a", stored.id)
        assertEquals(stored.version, items.get("a")!!.serverVersion)
        assertEquals(SyncStatus.SYNCED, items.get("a")!!.syncStatus)
    }

    @Test
    fun `item created and deleted before any push leaves nothing behind`() = runTest {
        items.insertLocal(local("a"))
        items.deleteLocal("a", now = 2)

        engine().sync()

        assertNull(items.get("a"))
        assertEquals(emptyList<RemoteItem>(), server.records())
    }

    @Test
    fun `delete after a lost create still reaches the server`() = runTest {
        items.insertLocal(local("a"))
        server.conditions = NetworkConditions(lostResponseRate = 1.0)
        engine().sync()
        server.conditions = NetworkConditions()
        items.deleteLocal("a", now = 2)

        engine().sync()

        assertNull(items.get("a"))
        assertTrue(server.records().single().deleted)
    }

    @Test
    fun `delete of a synced item becomes a server tombstone`() = runTest {
        items.insertLocal(local("a"))
        engine().sync()
        items.deleteLocal("a", now = 2)

        engine().sync()

        assertNull(items.get("a"))
        assertTrue(server.records().single().deleted)
    }

    @Test
    fun `offline run keeps everything queued and asks to retry`() = runTest {
        items.insertLocal(local("a"))
        server.conditions = NetworkConditions(offline = true)

        assertTrue(engine().sync() is SyncResult.RetryLater)
        assertEquals(1, db.outboxDao().pendingChanges().size)
    }

    @Test
    fun `server errors ask to retry`() = runTest {
        items.insertLocal(local("a"))
        server.conditions = NetworkConditions(errorRate = 1.0)

        assertTrue(engine().sync() is SyncResult.RetryLater)
    }

    @Test
    fun `record the server forgot is pushed again as new`() = runTest {
        items.insertLocal(local("a"))
        engine().sync()
        server = FakeReadingListServer()
        items.setReadLocal("a", isRead = true, now = 2)

        engine().sync()

        val stored = server.records().single()
        assertEquals(true, stored.isRead)
        assertEquals(stored.version, items.get("a")!!.serverVersion)
    }

    @Test
    fun `conflict pushes the local row on top of the server's version by default`() = runTest {
        items.insertLocal(local("a"))
        engine().sync()
        server.editFromAnotherDevice(server.records().single().copy(title = "Theirs"))
        items.setReadLocal("a", isRead = true, now = 2)

        engine().sync()

        val stored = server.records().single()
        assertEquals("Mine", stored.title)
        assertEquals(true, stored.isRead)
        assertEquals(SyncStatus.SYNCED, items.get("a")!!.syncStatus)
    }

    @Test
    fun `conflict resolved in the server's favour drops the local change`() = runTest {
        items.insertLocal(local("a"))
        engine().sync()
        server.editFromAnotherDevice(server.records().single().copy(title = "Theirs"))
        items.setReadLocal("a", isRead = true, now = 2)

        engine(resolver = { _, _, _ -> Resolution.TakeServer }).sync()

        val row = items.get("a")!!
        assertEquals("Theirs", row.title)
        assertEquals(false, row.isRead)
        assertEquals(SyncStatus.SYNCED, row.syncStatus)
        assertEquals(emptyList<Any>(), db.outboxDao().entries())
    }

    private fun local(id: String) = ReadingItemEntity(
        id = id,
        url = "https://example.com/$id",
        title = "Mine",
        note = "",
        isRead = false,
        updatedAt = 1,
        syncStatus = SyncStatus.PENDING,
    )

    private fun remote(id: String) = RemoteItem(
        id = id,
        url = "https://example.com/$id",
        title = "Title $id",
        note = "",
        isRead = false,
        version = 0,
    )
}
