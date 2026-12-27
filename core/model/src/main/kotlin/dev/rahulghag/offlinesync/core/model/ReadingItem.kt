package dev.rahulghag.offlinesync.core.model

/** A link saved to the reading list. Sync bookkeeping lives in the data layer, not here. */
data class ReadingItem(
    val id: ReadingItemId,
    val url: String,
    val title: String,
    val note: String = "",
    val isRead: Boolean = false,
) {
    /** What the list shows: the saved title, or the link's host when the title is blank. */
    val displayTitle: String
        get() = title.trim().ifEmpty { hostOf(url) }
}

@JvmInline
value class ReadingItemId(val value: String)

internal fun hostOf(url: String): String {
    val afterScheme = url.trim().substringAfter("://")
    val host = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#').substringAfter('@')
    return host.removePrefix("www.").substringBefore(':').ifEmpty { url.trim() }
}
