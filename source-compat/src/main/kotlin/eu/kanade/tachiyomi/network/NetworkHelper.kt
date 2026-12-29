package eu.kanade.tachiyomi.network

import com.dhiyugata.nimivue.next.network.HttpsSourceTransport
import com.dhiyugata.nimivue.next.network.SourceTransport
import com.dhiyugata.nimivue.next.network.SourceUrlPolicy
import okhttp3.HttpUrl

/**
 * Per-source network dependency, not a global DI service.
 * No raw OkHttp client, cookie store, proxy override, or unscoped network access.
 */
class NetworkHelper internal constructor(base: String, private val transport: SourceTransport) {
    constructor(base: String) : this(base, HttpsSourceTransport(base))
    private val scope = SourceUrlPolicy.base(base)
    val baseUrl: String = scope.toString()

    suspend fun fetch(url: HttpUrl): ByteArray {
        SourceUrlPolicy.validate(scope, url)
        return transport.fetch(url).also {
            require(it.size <= HttpsSourceTransport.MAX_BYTES) { "Catalog response too large" }
        }
    }
}
