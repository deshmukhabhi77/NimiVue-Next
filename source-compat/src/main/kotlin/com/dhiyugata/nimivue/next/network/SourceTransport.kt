package com.dhiyugata.nimivue.next.network

import okhttp3.HttpUrl

/** Explicit, user-selected HTTPS directory. Requests stay within that origin and path. */
object SourceUrlPolicy {
    fun base(value: String): HttpUrl {
        val url = RepositoryUrlPolicy.parse(value)
        require(url.encodedPath.endsWith("/")) { "Catalog base must end with /" }
        require(url.pathSegments.dropLast(1).all { safeSegment(it) }) { "Invalid base path" }
        return url
    }

    private fun safeSegment(value: String): Boolean =
        value.matches(Regex("[A-Za-z0-9_.-]{1,100}")) && value !in listOf(".", "..")

    fun validate(base: HttpUrl, request: HttpUrl) {
        require(request.toString().length <= 2048)
        val withoutQuery = request.newBuilder().query(null).build()
        RepositoryUrlPolicy.parse(withoutQuery.toString())
        require(RepositoryUrlPolicy.sameOrigin(base, request) &&
            request.encodedPath.startsWith(base.encodedPath)) { "Outside catalog scope" }
        val suffix = request.pathSegments.drop(base.pathSegments.size - 1)
        require(suffix.isNotEmpty() && suffix.all(::safeSegment)) { "Invalid catalog path" }
        require(request.queryParameterNames.all { it == "q" || it == "page" } &&
            request.querySize <= 2 &&
            request.queryParameterValues("q").size <= 1 &&
            request.queryParameterValues("page").size <= 1) { "Unsupported query" }
        request.queryParameter("q")?.let { require(it.length <= 200 && it.none { c -> c.isISOControl() }) }
        request.queryParameter("page")?.let { require(it.toIntOrNull()?.let { page -> page in 1..100 } == true) }
    }
}

fun interface SourceTransport {
    suspend fun fetch(url: HttpUrl): ByteArray
}

/** Same public-IPv4 DNS, no redirects/proxy, bounded decompression and cancellation as repository I/O. */
class HttpsSourceTransport(baseUrl: String) : SourceTransport {
    private val scope = SourceUrlPolicy.base(baseUrl)
    private val transport = RepositoryTransport()

    override suspend fun fetch(url: HttpUrl): ByteArray {
        SourceUrlPolicy.validate(scope, url)
        return transport.fetchValidated(url, MAX_BYTES)
    }

    companion object { const val MAX_BYTES = 256 * 1024 }
}
