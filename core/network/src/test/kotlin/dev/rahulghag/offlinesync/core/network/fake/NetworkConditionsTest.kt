package dev.rahulghag.offlinesync.core.network.fake

import kotlin.time.Duration.Companion.milliseconds
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NetworkConditionsTest {

    @Test
    fun `rates outside 0 to 1 and negative latency are rejected`() {
        assertThrows<IllegalArgumentException> { NetworkConditions(errorRate = 1.5) }
        assertThrows<IllegalArgumentException> { NetworkConditions(lostResponseRate = -0.1) }
        assertThrows<IllegalArgumentException> { NetworkConditions(latency = (-1).milliseconds) }
    }
}
