package dev.rahulghag.offlinesync.core.database

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PendingChangeTest {

    @Test
    fun `entries for one item fold into one change spanning their seqs`() {
        val pending = listOf(
            entry(1, "a", LocalChange.READ_CHANGED),
            entry(4, "a", LocalChange.READ_CHANGED),
            entry(6, "a", LocalChange.DELETED),
        ).coalesce()

        assertEquals(
            listOf(PendingChange("a", setOf(LocalChange.READ_CHANGED, LocalChange.DELETED), firstSeq = 1, lastSeq = 6)),
            pending,
        )
    }

    @Test
    fun `items keep the order they first entered the queue`() {
        val pending = listOf(
            entry(1, "b", LocalChange.CREATED),
            entry(2, "a", LocalChange.CREATED),
            entry(3, "b", LocalChange.READ_CHANGED),
            entry(4, "c", LocalChange.DELETED),
        ).coalesce()

        assertEquals(listOf("b", "a", "c"), pending.map { it.itemId })
        assertEquals(3L, pending.first().lastSeq)
    }

    @Test
    fun `a create deleted before its push was acknowledged is flagged`() {
        val change = listOf(entry(1, "a", LocalChange.CREATED), entry(2, "a", LocalChange.DELETED)).coalesce().single()

        assertTrue(change.isDelete)
        assertTrue(change.neverAcknowledged)
    }

    @Test
    fun `deleting an item the server acknowledged is a plain delete`() {
        val change =
            listOf(entry(1, "a", LocalChange.READ_CHANGED), entry(2, "a", LocalChange.DELETED)).coalesce().single()

        assertTrue(change.isDelete)
        assertFalse(change.neverAcknowledged)
    }

    @Test
    fun `an empty outbox has nothing to push`() {
        assertEquals(emptyList<PendingChange>(), emptyList<OutboxEntry>().coalesce())
    }

    private fun entry(seq: Long, itemId: String, change: LocalChange) =
        OutboxEntry(seq = seq, itemId = itemId, change = change, queuedAt = seq * 10)
}
