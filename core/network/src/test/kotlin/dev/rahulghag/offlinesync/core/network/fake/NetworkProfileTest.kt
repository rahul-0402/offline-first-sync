package dev.rahulghag.offlinesync.core.network.fake

import dev.rahulghag.offlinesync.core.network.ApiException
import dev.rahulghag.offlinesync.core.network.KtorReadingListApi
import dev.rahulghag.offlinesync.core.network.readingListHttpClient
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NetworkProfileTest {

    @Test
    fun `profiles are recognised from their conditions`() {
        NetworkProfile.entries.forEach { assertEquals(it, NetworkProfile.of(it.conditions)) }
        assertNull(NetworkProfile.of(NetworkConditions(errorRate = 0.5)))
    }

    @Test
    fun `flaky produces every outcome a sync run has to survive`() = runTest {
        val server = FakeReadingListServer(
            conditions = NetworkProfile.FLAKY.conditions,
            random = Random(seed = 7),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        val outcomes = readingListHttpClient(server.engine, FakeReadingListServer.BASE_URL).use { client ->
            val api = KtorReadingListApi(client)
            List(100) {
                try {
                    api.changesSince(0)
                    "ok"
                } catch (e: ApiException) {
                    "error ${e.status}"
                } catch (e: IOException) {
                    "lost"
                }
            }.groupingBy { it }.eachCount()
        }

        assertEquals(setOf("ok", "error 503", "lost"), outcomes.keys)
        assertTrue(outcomes.getValue("ok") > outcomes.getValue("lost"), "mostly usable: $outcomes")
    }
}
