package dev.rahulghag.offlinesync.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A reading-list record as the server stores it. Maps to the Room row in `:core:sync`, never to UI types. */
@Serializable
data class RemoteItem(
    val id: String,
    val url: String,
    val title: String,
    val note: String,
    val isRead: Boolean,
    val version: Long,
    /** Deletes stay on the server as tombstones, so a device that was offline still learns about them. */
    val deleted: Boolean = false,
)

@Serializable
data class ItemWrite(val url: String, val title: String, val note: String, val isRead: Boolean, val baseVersion: Long)

/**
 * One page of changes. Store [cursor] only after the page is applied locally; when [hasMore] is true, ask again
 * from it straight away.
 */
@Serializable
data class ChangePage(val items: List<RemoteItem>, val cursor: Long, val hasMore: Boolean)

/** Shared by the client and the fake server so both sides agree on the wire format. */
internal val NetworkJson = Json {
    // A newer server may add fields; an older client should keep working rather than fail the whole sync.
    ignoreUnknownKeys = true
    encodeDefaults = true
}
