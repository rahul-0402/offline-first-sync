package dev.rahulghag.offlinesync.core.network.fake

import dev.rahulghag.offlinesync.core.network.ApiException
import dev.rahulghag.offlinesync.core.network.ItemWrite
import dev.rahulghag.offlinesync.core.network.KtorReadingListApi
import dev.rahulghag.offlinesync.core.network.ReadingListApi
import dev.rahulghag.offlinesync.core.network.RemoteItem
import dev.rahulghag.offlinesync.core.network.WriteResult
import dev.rahulghag.offlinesync.core.network.readingListHttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class FakeReadingListServerTest {

    private val server = FakeReadingListServer()
    private val client = readingListHttpClient(server.engine, FakeReadingListServer.BASE_URL)
    private val api: ReadingListApi = KtorReadingListApi(client)

    @AfterEach
    fun tearDown() = client.close()

    @Test
    fun `new record is stored at the next version`() = runTest {
        val first = api.put("a", write(title = "A")).accepted()
        val second = api.put("b", write(title = "B")).accepted()

        assertEquals(1, first.version)
        assertEquals(2, second.version)
        assertEquals(listOf("a", "b"), server.records().map { it.id })
    }

    @Test
    fun `update based on the current version is accepted`() = runTest {
        val created = api.put("a", write(title = "A")).accepted()

        val updated = api.put("a", write(title = "A2", isRead = true, baseVersion = created.version)).accepted()

        assertEquals(RemoteItem("a", URL, "A2", "", isRead = true, version = 2), updated)
    }

    @Test
    fun `write based on a stale version is refused with the server's record`() = runTest {
        val created = api.put("a", write(title = "A")).accepted()
        val theirs = server.editFromAnotherDevice(created.copy(title = "Theirs"))

        val result = api.put("a", write(title = "Mine", baseVersion = created.version))

        assertEquals(WriteResult.Conflict(theirs), result)
        assertEquals("Theirs", server.records().single().title)
    }

    @Test
    fun `creating an id the server already has is a conflict, not an overwrite`() = runTest {
        val existing = api.put("a", write(title = "First")).accepted()

        assertEquals(WriteResult.Conflict(existing), api.put("a", write(title = "Second")))
    }

    @Test
    fun `delete leaves a tombstone that is pulled like any other change`() = runTest {
        val created = api.put("a", write()).accepted()
        val cursor = api.changesSince(0).cursor

        val tombstone = api.delete("a", created.version).accepted()

        assertTrue(tombstone.deleted)
        assertEquals(listOf(tombstone), api.changesSince(cursor).items)
    }

    @Test
    fun `repeating a delete with the tombstone's version changes nothing`() = runTest {
        val created = api.put("a", write()).accepted()
        val tombstone = api.delete("a", created.version).accepted()

        assertEquals(WriteResult.Accepted(tombstone), api.delete("a", tombstone.version))
        assertEquals(tombstone.version, api.changesSince(0).cursor)
    }

    @Test
    fun `delete of a record changed elsewhere is a conflict`() = runTest {
        val created = api.put("a", write()).accepted()
        val theirs = server.editFromAnotherDevice(created.copy(isRead = true))

        assertEquals(WriteResult.Conflict(theirs), api.delete("a", created.version))
        assertFalse(server.records().single().deleted)
    }

    @Test
    fun `writes to records the server never had are rejected as not retryable`() = runTest {
        val update = assertThrows<ApiException> { api.put("ghost", write(baseVersion = 3)) }
        val delete = assertThrows<ApiException> { api.delete("ghost", 0) }

        assertEquals(404, update.status)
        assertEquals(404, delete.status)
        assertFalse(update.isRetryable)
    }

    @Test
    fun `changes come back in version order from the cursor`() = runTest {
        val a = api.put("a", write()).accepted()
        api.put("b", write()).accepted()
        val cursor = api.changesSince(0).cursor
        val aRead = api.put("a", write(isRead = true, baseVersion = a.version)).accepted()
        val c = api.put("c", write()).accepted()

        val page = api.changesSince(cursor)

        assertEquals(listOf(aRead, c), page.items)
        assertEquals(c.version, page.cursor)
        assertFalse(page.hasMore)
    }

    @Test
    fun `large deltas are paged and the cursor resumes after the last item`() = runTest {
        repeat(5) { api.put("item-$it", write()) }

        val first = api.changesSince(0, limit = 2)
        val second = api.changesSince(first.cursor, limit = 2)
        val last = api.changesSince(second.cursor, limit = 2)

        assertEquals(listOf("item-0", "item-1"), first.items.map { it.id })
        assertTrue(first.hasMore)
        assertEquals(listOf("item-2", "item-3"), second.items.map { it.id })
        assertEquals(listOf("item-4"), last.items.map { it.id })
        assertFalse(last.hasMore)
    }

    @Test
    fun `nothing new returns an empty page at the same cursor`() = runTest {
        api.put("a", write())
        val cursor = api.changesSince(0).cursor

        val page = api.changesSince(cursor)

        assertEquals(emptyList<RemoteItem>(), page.items)
        assertEquals(cursor, page.cursor)
    }

    @Test
    fun `ids that need escaping round-trip`() = runTest {
        val created = api.put("a b/c?d", write()).accepted()

        assertEquals("a b/c?d", created.id)
        assertEquals("a b/c?d", server.records().single().id)
    }

    @Test
    fun `invalid paging parameters are 400 and not retryable`() = runTest {
        val e = assertThrows<ApiException> { api.changesSince(-1) }

        assertEquals(400, e.status)
        assertFalse(e.isRetryable)
        assertThrows<ApiException> { api.changesSince(0, limit = ReadingListApi.MAX_PAGE_SIZE + 1) }
    }

    @Test
    fun `unknown routes are 404`() = runTest {
        assertEquals(HttpStatusCode.NotFound, client.get("items/a").status)
        assertEquals(HttpStatusCode.NotFound, client.get("nope").status)
    }

    @Test
    fun `malformed bodies and missing parameters are 400`() = runTest {
        assertEquals(HttpStatusCode.BadRequest, rawPut("a", """{"url":1}""").status)
        assertEquals(HttpStatusCode.BadRequest, rawDelete("a").status)
    }

    @Test
    fun `offline fails to connect and changes nothing`() = runTest {
        server.conditions = NetworkConditions(offline = true)

        assertThrows<IOException> { api.put("a", write()) }
        assertEquals(emptyList<RemoteItem>(), server.records())
    }

    @Test
    fun `injected errors are retryable 503s that change nothing`() = runTest {
        server.conditions = NetworkConditions(errorRate = 1.0)

        val e = assertThrows<ApiException> { api.put("a", write()) }

        assertEquals(503, e.status)
        assertTrue(e.isRetryable)
        assertEquals(emptyList<RemoteItem>(), server.records())
    }

    @Test
    fun `a lost response still applies the write, so the retry meets it as a conflict`() = runTest {
        server.conditions = NetworkConditions(lostResponseRate = 1.0)
        assertThrows<IOException> { api.put("a", write(title = "A")) }

        server.conditions = NetworkConditions()
        val retry = api.put("a", write(title = "A"))

        assertEquals(WriteResult.Conflict(server.records().single()), retry)
        assertEquals("A", server.records().single().title)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `latency delays the response by the configured time`() = runTest {
        val slow = FakeReadingListServer(
            conditions = NetworkConditions(latency = 1_500.milliseconds),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        val start = testTimeSource.markNow()

        readingListHttpClient(slow.engine, FakeReadingListServer.BASE_URL).use {
            KtorReadingListApi(it).changesSince(0)
        }

        assertEquals(1_500.milliseconds, start.elapsedNow())
    }

    private suspend fun rawPut(id: String, json: String): HttpResponse = client.put("items/$id") {
        header(HttpHeaders.ContentType, "application/json")
        setBody(json)
    }

    private suspend fun rawDelete(id: String): HttpResponse = client.delete("items/$id")

    private fun WriteResult.accepted(): RemoteItem = (this as WriteResult.Accepted).item

    private fun write(title: String = "", isRead: Boolean = false, baseVersion: Long = 0) =
        ItemWrite(url = URL, title = title, note = "", isRead = isRead, baseVersion = baseVersion)

    private companion object {
        const val URL = "https://example.com/a"
    }
}
