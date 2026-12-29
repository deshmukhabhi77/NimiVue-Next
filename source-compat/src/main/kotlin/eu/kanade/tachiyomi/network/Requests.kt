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

/** Construction only; these requests are not accepted by the scoped catalog transport. */
fun POST(url: String, headers: Headers = Headers.Builder().build(),
    body: okhttp3.RequestBody = okhttp3.FormBody.Builder().build(),
    cache: CacheControl = CacheControl.FORCE_NETWORK): Request =
    Request.Builder().url(url).headers(headers).cacheControl(cache).post(body).build()

fun PUT(url: String, headers: Headers = Headers.Builder().build(),
    body: okhttp3.RequestBody = okhttp3.FormBody.Builder().build(),
    cache: CacheControl = CacheControl.FORCE_NETWORK): Request =
    Request.Builder().url(url).headers(headers).cacheControl(cache).put(body).build()

fun DELETE(url: String, headers: Headers = Headers.Builder().build(),
    body: okhttp3.RequestBody = okhttp3.FormBody.Builder().build(),
    cache: CacheControl = CacheControl.FORCE_NETWORK): Request =
    Request.Builder().url(url).headers(headers).cacheControl(cache).delete(body).build()
