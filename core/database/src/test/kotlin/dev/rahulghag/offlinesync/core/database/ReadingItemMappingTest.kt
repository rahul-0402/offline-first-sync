package dev.rahulghag.offlinesync.core.database

import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.core.model.ReadingItemId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class ReadingItemMappingTest {

    private val item = ReadingItem(
        id = ReadingItemId("42"),
        url = "https://example.com/post",
        title = "Post",
        note = "read later",
        isRead = true,
    )

    @Test
    fun `local edit is stamped and pending`() {
        val entity = item.toPendingEntity(now = 1_000)

        assertEquals(1_000L, entity.updatedAt)
        assertEquals(SyncStatus.PENDING, entity.syncStatus)
        assertFalse(entity.isTombstone)
    }

    @Test
    fun `editing a deleted item brings it back`() {
        val tombstone = item.toPendingEntity(now = 1).copy(deletedAt = 1, syncStatus = SyncStatus.SYNCED)

        val restored = tombstone.toModel().toPendingEntity(now = 2)

        assertFalse(restored.isTombstone)
        assertEquals(SyncStatus.PENDING, restored.syncStatus)
    }

    @Test
    fun `round trip keeps every user-visible field`() {
        assertEquals(item, item.toPendingEntity(now = 1).toModel())
    }
}
