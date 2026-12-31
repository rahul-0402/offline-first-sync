package dev.rahulghag.offlinesync.core.database

/**
 * A record as the server last stored it. `:core:sync` maps the network type to this, so the database module doesn't
 * depend on the network one.
 */
data class ServerRecord(
    val id: String,
    val url: String,
    val title: String,
    val note: String,
    val isRead: Boolean,
    val version: Long,
    val deleted: Boolean,
)
