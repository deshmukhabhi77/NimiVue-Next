package com.dhiyugata.nimivue.next.network

import eu.kanade.tachiyomi.network.GET
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object RepositoryUrlPolicy {
    fun parse(value: String): HttpUrl {
        require(value.length in 1..2048 && value == value.trim()) { "Invalid URL length or whitespace" }
        val url = requireNotNull(value.toHttpUrlOrNull()) { "Invalid URL" }
        require(url.isHttps && url.username.isEmpty() && url.password.isEmpty() &&
            url.fragment == null && url.query == null && url.port == 443) { "HTTPS URL required" }
        require(url.host.contains('.') && url.host.any { it.isLetter() } && !url.host.contains(':') &&
            !url.host.endsWith(".local") && !url.host.endsWith(".localhost") &&
            !url.host.endsWith(".internal") && !url.host.endsWith('.')) { "Public DNS hostname required" }
        return url
    }

    fun sameOrigin(first: HttpUrl, second: HttpUrl): Boolean =
        first.scheme == second.scheme && first.host == second.host && first.port == second.port

    fun publicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress) return false
        val bytes = address.address.map { it.toInt() and 255 }
        // Use public IPv4 only in this first release; deny IPv6 transition and scoped routes.
        if (bytes.size != 4) return false
        val a = bytes[0]; val b = bytes[1]; val c = bytes[2]
        return !(a == 0 || a == 10 || a == 127 || a >= 224 ||
            (a == 100 && b in 64..127) || (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
            (a == 192 && b == 0 && c in listOf(0, 2)) ||
            (a == 198 && b in 18..19) || (a == 198 && b == 51 && c == 100) ||
            (a == 203 && b == 0 && c == 113))
    }
}

fun interface MetadataTransport {
    suspend fun fetch(url: HttpUrl): ByteArray
}

/** Shared direct HTTPS client policy, confined to the first-party network module. */
internal object PublicHttpsClient {
    fun builder(): OkHttpClient.Builder = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .proxy(Proxy.NO_PROXY)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val addresses = Dns.SYSTEM.lookup(hostname)
                if (addresses.isEmpty() || addresses.any { !RepositoryUrlPolicy.publicAddress(it) }) {
                    // Only public IPv4 addresses are used. Private IPv4 answers fail closed.
                    val publicV4 = addresses.filter(RepositoryUrlPolicy::publicAddress)
                    val privateV4 = addresses.filter { it.address.size == 4 && !RepositoryUrlPolicy.publicAddress(it) }
                    if (publicV4.isEmpty() || privateV4.isNotEmpty()) throw UnknownHostException("No approved public IPv4")
                    return publicV4
                }
                return addresses
            }
        })
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)

}

class RepositoryTransport : MetadataTransport {
    private val client = PublicHttpsClient.builder().build()

    override suspend fun fetch(url: HttpUrl): ByteArray {
        RepositoryUrlPolicy.parse(url.toString())
        return fetchValidated(url, MAX_BYTES)
    }

    // Callers in this module must validate URL scope before entering here.
    internal suspend fun fetchValidated(url: HttpUrl, limit: Int): ByteArray =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(GET(url))
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use {
                            if (!it.isSuccessful) throw IOException("Repository HTTP status ${it.code}")
                            val body = requireNotNull(it.body)
                            if (body.contentLength() > limit) throw IOException("Response too large")
                            unpack(body.byteStream().use { stream -> readBounded(stream, limit) }, limit)
                        }
                        if (continuation.isActive) continuation.resume(result)
                    } catch (e: Exception) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }
                }
            })
        }

    companion object {
        const val MAX_BYTES = 4 * 1024 * 1024
        internal fun readBounded(input: InputStream, limit: Int = MAX_BYTES): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (out.size() + count > limit) throw IOException("Response too large")
                out.write(buffer, 0, count)
            }
            return out.toByteArray()
        }
        internal fun unpack(bytes: ByteArray, limit: Int = MAX_BYTES): ByteArray {
            require(bytes.size <= limit)
            return if (bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) {
                GZIPInputStream(ByteArrayInputStream(bytes)).use { readBounded(it, limit) }
            } else bytes
        }
    }
}
