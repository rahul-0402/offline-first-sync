package dev.rahulghag.offlinesync.core.sync

import dev.rahulghag.offlinesync.core.database.LocalChange
import dev.rahulghag.offlinesync.core.database.LocalChange.CREATED
import dev.rahulghag.offlinesync.core.database.LocalChange.DELETED
import dev.rahulghag.offlinesync.core.database.LocalChange.READ_CHANGED
import dev.rahulghag.offlinesync.core.database.ReadingItemEntity
import dev.rahulghag.offlinesync.core.database.SyncStatus
import dev.rahulghag.offlinesync.core.network.RemoteItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ConflictResolverTest {

    private val resolver = ConflictResolver.LastWriterWinsPerField

    @Test
    fun `read flag changed here wins and the title changed elsewhere is kept`() {
        val resolution = resolve(
            local = local(isRead = true),
            changes = setOf(READ_CHANGED),
            server = server(title = "Theirs", isRead = false),
        )

        assertEquals(Resolution.Push(local(isRead = true).copy(title = "Theirs")), resolution)
    }

    @Test
    fun `read flag not changed here takes the server's value`() {
        val resolution = resolve(
            local = local(isRead = false),
            changes = setOf(CREATED),
            server = server(isRead = true, title = "Theirs"),
        )

        assertEquals(Resolution.TakeServer, resolution)
    }

    @Test
    fun `lost create with no later edit anywhere takes the server's copy instead of writing it again`() {
        assertEquals(Resolution.TakeServer, resolve(local(), setOf(CREATED), server()))
    }

    @Test
    fun `lost create followed by a read toggle pushes only the toggle`() {
        val resolution = resolve(
            local = local(isRead = true),
            changes = setOf(CREATED, READ_CHANGED),
            server = server(title = "Theirs"),
        )

        assertEquals(Resolution.Push(local(isRead = true).copy(title = "Theirs")), resolution)
    }

    @Test
    fun `both devices set the same read flag so there is nothing to push`() {
        assertEquals(
            Resolution.TakeServer,
            resolve(local(isRead = true), setOf(READ_CHANGED), server(isRead = true)),
        )
    }

    @Test
    fun `local delete wins over an edit made elsewhere`() {
        val tombstone = local().copy(deletedAt = 5)

        assertEquals(
            Resolution.Push(tombstone),
            resolve(tombstone, setOf(READ_CHANGED, DELETED), server(title = "Theirs")),
        )
    }

    @Test
    fun `delete made elsewhere wins over a local edit`() {
        assertEquals(
            Resolution.TakeServer,
            resolve(local(isRead = true), setOf(READ_CHANGED), server(deleted = true)),
        )
    }

    @Test
    fun `delete on both sides needs no second delete`() {
        assertEquals(
            Resolution.TakeServer,
            resolve(local().copy(deletedAt = 5), setOf(DELETED), server(deleted = true)),
        )
    }

    @Test
    fun `merge keeps the local row's bookkeeping`() {
        val row = local(isRead = true).copy(updatedAt = 42, serverVersion = 3)

        val pushed = (resolve(row, setOf(READ_CHANGED), server(title = "Theirs")) as Resolution.Push).item

        assertEquals(42L, pushed.updatedAt)
        assertEquals(3L, pushed.serverVersion)
        assertEquals(SyncStatus.PENDING, pushed.syncStatus)
    }

    private fun resolve(local: ReadingItemEntity, changes: Set<LocalChange>, server: RemoteItem) =
        resolver.resolve(local, changes, server)

    private fun local(isRead: Boolean = false) = ReadingItemEntity(
        id = "a",
        url = "https://example.com/a",
        title = "Mine",
        note = "",
        isRead = isRead,
        updatedAt = 1,
        syncStatus = SyncStatus.PENDING,
        serverVersion = 1,
    )

    private fun server(title: String = "Mine", isRead: Boolean = false, deleted: Boolean = false) = RemoteItem(
        id = "a",
        url = "https://example.com/a",
        title = title,
        note = "",
        isRead = isRead,
        version = 4,
        deleted = deleted,
    )
}
