package dev.rahulghag.offlinesync.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ReadingItemTest {

    @Test
    fun `saved title wins over the host`() {
        assertEquals("Offline first", item(url = "https://example.com/a", title = " Offline first ").displayTitle)
    }

    @Test
    fun `blank title falls back to the host`() {
        assertEquals(
            "developer.android.com",
            item(url = "https://developer.android.com/topic", title = "  ").displayTitle,
        )
    }

    @ParameterizedTest
    @CsvSource(
        "https://www.example.com/path?q=1, example.com",
        "http://user@example.com:8080/x, example.com",
        "example.com/no-scheme, example.com",
        "https://example.com#frag, example.com",
        "not a url, not a url",
    )
    fun `host is extracted from common url shapes`(url: String, expected: String) {
        assertEquals(expected, hostOf(url))
    }

    private fun item(url: String, title: String) = ReadingItem(id = ReadingItemId("1"), url = url, title = title)
}
