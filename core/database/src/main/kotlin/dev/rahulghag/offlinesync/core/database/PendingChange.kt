package dev.rahulghag.offlinesync.core.database

/** Everything queued for one item since its last acknowledged push: what the drain turns into one request. */
data class PendingChange(
    val itemId: String,
    val changes: Set<LocalChange>,
    /** Where this item sits in the queue: the seq of its oldest entry. */
    val firstSeq: Long,
    /** Pass to [OutboxDao.remove] once the push is acknowledged. */
    val lastSeq: Long,
) {
    val isDelete: Boolean get() = LocalChange.DELETED in changes

    /**
     * Created and deleted before the server acknowledged the create. That doesn't mean the server never saw it: a
     * push can be applied and its response lost. So the delete still goes out, based on version 0: a 404 means the
     * create never landed and the tombstone can go; a 409 hands back the record the lost create made.
     */
    val neverAcknowledged: Boolean get() = LocalChange.CREATED in changes && isDelete
}

/**
 * Folds outbox entries into one [PendingChange] per item, in the order each item first entered the queue. Pushes
 * carry whole records, so ten toggles of the read flag between syncs are one request, not ten.
 */
fun List<OutboxEntry>.coalesce(): List<PendingChange> = groupBy { it.itemId }
    .map { (itemId, entries) ->
        PendingChange(
            itemId = itemId,
            changes = entries.mapTo(mutableSetOf()) { it.change },
            firstSeq = entries.minOf { it.seq },
            lastSeq = entries.maxOf { it.seq },
        )
    }
    .sortedBy { it.firstSeq }
