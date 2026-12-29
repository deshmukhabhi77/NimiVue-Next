package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.network.HttpsSourceTransport
import com.dhiyugata.nimivue.next.network.SourceTransport
import com.dhiyugata.nimivue.next.network.SourceUrlPolicy
import com.dhiyugata.nimivue.next.source.LocalCatalog
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.animesource.model.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import java.nio.ByteBuffer
import java.security.MessageDigest

/** First-party JSON metadata protocol. No playback URLs, scraping or external code. */
class HttpCatalogSource internal constructor(base: String, transport: SourceTransport) :
    AnimeHttpSource(base, transport) {
    constructor(base: String) : this(base, HttpsSourceTransport(base))
    private val directory = SourceUrlPolicy.base(baseUrl)
    override val name = "HTTPS catalog"
    override val lang = ""
    override val id: Long = (ByteBuffer.wrap(MessageDigest.getInstance("SHA-256")
        .digest(baseUrl.toByteArray(Charsets.UTF_8))).long and Long.MAX_VALUE).coerceAtLeast(1L)
    private val identifier = Regex("[A-Za-z0-9_.-]{1,100}")

    private fun titlePath(anime: SAnime, episodes: Boolean): HttpUrl {
        require(identifier.matches(anime.url) && anime.url !in listOf(".", ".."))
        return directory.newBuilder().addPathSegment("titles").addPathSegment(anime.url).apply {
            if (episodes) addPathSegment("episodes")
        }.build()
    }
    private fun document(bytes: ByteArray) = LocalCatalog.parse(bytes.toString(Charsets.UTF_8))
    private fun page(bytes: ByteArray): AnimesPage {
        val json = bytes.toString(Charsets.UTF_8)
        val catalog = LocalCatalog.parse(json)
        val next = Json.parseToJsonElement(json).jsonObject["hasNextPage"]?.let {
            requireNotNull(it.jsonPrimitive.booleanOrNull) { "Invalid page flag" }
        } ?: false
        val titles = catalog.search("").animes
        require(titles.none { it.url in listOf(".", "..") })
        return AnimesPage(titles, next)
    }
    private fun requireTitle(catalog: LocalCatalog, anime: SAnime): SAnime =
        catalog.search("").animes.single().also { require(it.url == anime.url) { "Wrong title identity" } }

    override fun popularAnimeRequest(page: Int): HttpUrl =
        directory.newBuilder().addPathSegment("popular").addQueryParameter("page", page.toString()).build()
    override fun popularAnimeParse(bytes: ByteArray) = page(bytes)
    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): HttpUrl =
        directory.newBuilder().addPathSegment("search").addQueryParameter("q", query)
            .addQueryParameter("page", page.toString()).build()
    override fun searchAnimeParse(bytes: ByteArray) = page(bytes)
    override fun animeDetailsRequest(anime: SAnime) = titlePath(anime, false)
    override fun animeDetailsParse(bytes: ByteArray, anime: SAnime): SAnime =
        requireTitle(document(bytes), anime).apply { initialized = true }
    override fun episodeListRequest(anime: SAnime) = titlePath(anime, true)
    override fun episodeListParse(bytes: ByteArray, anime: SAnime): List<SEpisode> {
        val catalog = document(bytes)
        requireTitle(catalog, anime)
        return catalog.episodes(anime.url)
    }
}
