@file:Suppress("FunctionName")
package eu.kanade.tachiyomi.network

import okhttp3.CacheControl
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** Request construction only; all actual repository I/O goes through Nimi's restricted transport. */
fun GET(url: String, headers: Headers = Headers.Builder().build(),
    cache: CacheControl = CacheControl.FORCE_NETWORK): Request = GET(url.toHttpUrl(), headers, cache)

fun GET(url: HttpUrl, headers: Headers = Headers.Builder().build(),
    cache: CacheControl = CacheControl.FORCE_NETWORK): Request =
    Request.Builder().url(url).headers(headers).cacheControl(cache).get().build()
