package dev.rahulghag.offlinesync.core.network

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ApiExceptionTest {

    @ParameterizedTest
    @CsvSource("500, true", "503, true", "408, true", "429, true", "400, false", "404, false", "422, false")
    fun `only server and throttling failures are worth retrying`(status: Int, retryable: Boolean) {
        assertEquals(retryable, ApiException(status, "").isRetryable)
    }
}
