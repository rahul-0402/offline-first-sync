package dev.rahulghag.offlinesync.core.network

/**
 * The server's side of the reading list.
 *
 * Every record carries a server-assigned [RemoteItem.version]. A write names the version it was based on, and the
 * server refuses it with [WriteResult.Conflict] when someone else has changed the record since, instead of
 * overwriting their change. Versions come from one counter across all records, so the highest version seen is also
 * the cursor for the next [changesSince].
 *
 * Transport failures surface as exceptions: `java.io.IOException` when the server couldn't be reached or the
 * response was lost, [ApiException] for statuses the protocol doesn't define.
 */
interface ReadingListApi {

    /** Records changed after [cursor], oldest change first, deletes included. Pass 0 to get everything. */
    suspend fun changesSince(cursor: Long, limit: Int = DEFAULT_PAGE_SIZE): ChangePage

    /** Creates or updates [id]. A [ItemWrite.baseVersion] of 0 means the record is new to the server. */
    suspend fun put(id: String, write: ItemWrite): WriteResult

    /** Deletes [id], leaving a tombstone that other devices pull like any other change. */
    suspend fun delete(id: String, baseVersion: Long): WriteResult

    companion object {
        const val DEFAULT_PAGE_SIZE = 100
        const val MAX_PAGE_SIZE = 500
    }
}

sealed interface WriteResult {
    /** The server stored the write. [item] carries the new version to base the next write on. */
    data class Accepted(val item: RemoteItem) : WriteResult

    /** The record changed since the write's base version. [current] is what the server holds now. */
    data class Conflict(val current: RemoteItem) : WriteResult
}

/** The server answered with a status the protocol doesn't define a result for. */
class ApiException(val status: Int, message: String) : Exception(message) {

    /** Server-side and throttling failures can succeed later; anything else is a bug in the request. */
    val isRetryable: Boolean
        get() = status >= 500 || status == 408 || status == 429
}
