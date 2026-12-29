package dev.rahulghag.offlinesync.core.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.serialization.kotlinx.json.json

class KtorReadingListApi(private val client: HttpClient) : ReadingListApi {

    override suspend fun changesSince(cursor: Long, limit: Int): ChangePage {
        val response = client.get("items") {
            parameter("since", cursor)
            parameter("limit", limit)
        }
        if (response.status != HttpStatusCode.OK) throw response.toApiException()
        return response.body()
    }

    override suspend fun put(id: String, write: ItemWrite): WriteResult = client.put(itemPath(id)) {
        contentType(ContentType.Application.Json)
        setBody(write)
    }.toWriteResult()

    override suspend fun delete(id: String, baseVersion: Long): WriteResult = client.delete(itemPath(id)) {
        parameter("baseVersion", baseVersion)
    }.toWriteResult()

    private fun itemPath(id: String) = "items/${id.encodeURLPathPart()}"

    private suspend fun HttpResponse.toWriteResult(): WriteResult = when (status) {
        HttpStatusCode.OK -> WriteResult.Accepted(body())
        HttpStatusCode.Conflict -> WriteResult.Conflict(body())
        else -> throw toApiException()
    }

    private suspend fun HttpResponse.toApiException() = ApiException(
        status.value,
        "${call.request.method.value} ${call.request.url.encodedPath}: $status ${bodyAsText()}",
    )
}

/**
 * The client every [KtorReadingListApi] should be built on. Statuses are checked by the API itself, because 409 is
 * an expected answer, not an error.
 */
fun readingListHttpClient(engine: HttpClientEngine, baseUrl: String): HttpClient = HttpClient(engine) {
    expectSuccess = false
    install(ContentNegotiation) { json(NetworkJson) }
    defaultRequest { url(baseUrl.ensureTrailingSlash()) }
}

// Without it, relative paths replace the last segment of the base URL instead of being appended to it.
private fun String.ensureTrailingSlash() = if (endsWith('/')) this else "$this/"
