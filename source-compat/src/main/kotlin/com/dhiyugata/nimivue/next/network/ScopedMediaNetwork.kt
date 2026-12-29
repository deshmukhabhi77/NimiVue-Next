package com.dhiyugata.nimivue.next.network

import okhttp3.Call
import okhttp3.Request
import java.io.Closeable
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** One player, one exact HTTPS URL. Only progressive MP4 byte-range GETs are accepted. */
class ScopedMediaNetwork(private val target: CatalogVideoTarget) : Closeable {
    private val closed = AtomicBoolean(false)
    private val client = PublicHttpsClient.builder()
        .retryOnConnectionFailure(false)
        .callTimeout(0, TimeUnit.SECONDS) // A long stream is allowed; connect/read timeouts still apply.
        .addInterceptor { chain ->
            val request = chain.request()
            if (closed.get() || !allows(target, request)) throw IOException("Media request is outside its authorized scope")
            val response = chain.proceed(request.newBuilder().header("Accept-Encoding", "identity").build())
            if (response.isSuccessful && !acceptsResponse(response.header("Content-Type"), response.header("Content-Encoding"), response.code)) {
                response.close()
                throw IOException("Expected a direct MP4 response")
            }
            response
        }.build()

    val calls: Call.Factory = Call.Factory { request ->
        client.newCall(request).also { if (closed.get()) it.cancel() }
    }

    override fun close() {
        closed.set(true)
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
    }

    companion object {
        internal fun allows(target: CatalogVideoTarget, request: Request): Boolean =
            request.method == "GET" && request.url == target.url &&
                request.header("Authorization") == null && request.header("Cookie") == null &&
                request.header("Proxy-Authorization") == null

        internal fun acceptsResponse(contentType: String?, encoding: String?, code: Int): Boolean =
            code in listOf(200, 206) && contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT) == "video/mp4" &&
                (encoding == null || encoding.equals("identity", ignoreCase = true))
    }
}
