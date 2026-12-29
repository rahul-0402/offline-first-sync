package dev.rahulghag.offlinesync.core.network.fake

import dev.rahulghag.offlinesync.core.network.ItemWrite
import dev.rahulghag.offlinesync.core.network.NetworkJson
import dev.rahulghag.offlinesync.core.network.ReadingListApi
import dev.rahulghag.offlinesync.core.network.RemoteItem
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.decodeURLPart
import io.ktor.http.headersOf
import java.net.ConnectException
import java.net.SocketTimeoutException
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString

/**
 * An in-process stand-in for the reading-list backend, served through Ktor's [MockEngine] so the app's client code,
 * serialization and status handling are exactly what a real server would exercise.
 *
 * Routes, relative to [BASE_URL]:
 * - `GET items?since=&limit=`: changes after a cursor ([ReadingListApi.changesSince])
 * - `PUT items/{id}` with an [ItemWrite]: 200 with the stored record, 409 with the current one if the base is stale
 * - `DELETE items/{id}?baseVersion=`: same answers; the record becomes a tombstone
 *
 * State lives in memory and is lost with the process. [conditions] can be changed at any time, including while
 * requests are in flight; each request reads it once, when it arrives.
 */
class FakeReadingListServer(
    @Volatile var conditions: NetworkConditions = NetworkConditions(),
    private val random: Random = Random.Default,
    /** Where requests are served. Tests pass their test dispatcher so [NetworkConditions.latency] is virtual time. */
    dispatcher: CoroutineDispatcher? = null,
) {
    private val store = VersionedStore()

    val engine: HttpClientEngine = MockEngine(
        MockEngineConfig().apply {
            dispatcher?.let { this.dispatcher = it }
            addHandler { request -> serve(request) }
        },
    )

    /** Everything the server holds, tombstones included, in version order. */
    fun records(): List<RemoteItem> = store.snapshot()

    /**
     * Changes a record the way another device would, bypassing the network and the version check. Sync
     * tests use it to set up conflicts. Returns the record with its new version.
     */
    fun editFromAnotherDevice(item: RemoteItem): RemoteItem = store.overwrite(item)

    private suspend fun MockRequestHandleScope.serve(request: HttpRequestData): HttpResponseData {
        val current = conditions
        if (current.offline) throw ConnectException("Fake server: offline")
        delay(current.latency)
        if (random.nextDouble() < current.errorRate) {
            return respondText("injected failure", HttpStatusCode.ServiceUnavailable)
        }
        val response = route(request)
        if (random.nextDouble() < current.lostResponseRate) {
            throw SocketTimeoutException("Fake server: response lost after the request was handled")
        }
        return response
    }

    private suspend fun MockRequestHandleScope.route(request: HttpRequestData): HttpResponseData {
        val path = request.url.encodedPath.removePrefix(BASE_PATH)
        val id = path.removePrefix("items/").takeIf { it != path && it.isNotEmpty() }?.decodeURLPart()
        val params = request.url.parameters
        return when {
            path == "items" && request.method == HttpMethod.Get -> {
                val since = params["since"]?.toLongOrNull() ?: 0L
                val limit = params["limit"]?.toIntOrNull() ?: ReadingListApi.DEFAULT_PAGE_SIZE
                if (since < 0 || limit !in 1..ReadingListApi.MAX_PAGE_SIZE) {
                    respondText("since must be >= 0 and limit in 1..${ReadingListApi.MAX_PAGE_SIZE}", BadRequest)
                } else {
                    respondJson(NetworkJson.encodeToString(store.changesSince(since, limit)), HttpStatusCode.OK)
                }
            }

            id != null && request.method == HttpMethod.Put -> {
                val write = try {
                    NetworkJson.decodeFromString<ItemWrite>(request.body.toByteArray().decodeToString())
                } catch (e: SerializationException) {
                    return respondText("malformed body: ${e.message}", BadRequest)
                } catch (e: IllegalArgumentException) {
                    return respondText("malformed body: ${e.message}", BadRequest)
                }
                respondResult(store.put(id, write))
            }

            id != null && request.method == HttpMethod.Delete -> {
                val baseVersion = params["baseVersion"]?.toLongOrNull()
                    ?: return respondText("baseVersion is required", BadRequest)
                respondResult(store.delete(id, baseVersion))
            }

            else -> respondText("no route for ${request.method.value} ${request.url.encodedPath}", NotFound)
        }
    }

    private fun MockRequestHandleScope.respondResult(result: VersionedStore.Result) = when (result) {
        is VersionedStore.Result.Stored -> respondJson(NetworkJson.encodeToString(result.item), HttpStatusCode.OK)
        is VersionedStore.Result.Stale -> respondJson(NetworkJson.encodeToString(result.current), Conflict)
        VersionedStore.Result.Unknown -> respondText("no such record at that version", NotFound)
    }

    private fun MockRequestHandleScope.respondJson(json: String, status: HttpStatusCode) =
        respond(json, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))

    private fun MockRequestHandleScope.respondText(text: String, status: HttpStatusCode) =
        respond(text, status, headersOf(HttpHeaders.ContentType, ContentType.Text.Plain.toString()))

    companion object {
        const val BASE_URL = "https://reading-list.fake/api/"
        private const val BASE_PATH = "/api/"
        private val BadRequest = HttpStatusCode.BadRequest
        private val NotFound = HttpStatusCode.NotFound
        private val Conflict = HttpStatusCode.Conflict
    }
}
