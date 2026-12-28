package dev.rahulghag.offlinesync.feature.list

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class NormalizeLinkTest {

    @ParameterizedTest
    @CsvSource(
        "https://example.com/a, https://example.com/a",
        "HTTP://example.com, HTTP://example.com",
        "'  example.com/a  ', https://example.com/a",
        "www.example.com?q=1, https://www.example.com?q=1",
    )
    fun `accepts pasted links`(input: String, expected: String) {
        assertEquals(expected, normalizeLink(input))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "   ", "not a link", "localhost", "ftp://example.com", "https://", ".com", "example."])
    fun `rejects things that aren't web links`(input: String) {
        assertNull(normalizeLink(input))
    }
}
