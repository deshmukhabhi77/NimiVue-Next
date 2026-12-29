package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.network.HttpsSourceTransport
import com.dhiyugata.nimivue.next.network.SourceTransport
import com.dhiyugata.nimivue.next.network.SourceUrlPolicy
import eu.kanade.tachiyomi.animesource.model.*
import eu.kanade.tachiyomi.animesource.online.ParsedAnimeHttpSource
import okhttp3.HttpUrl
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.nio.ByteBuffer
import java.security.MessageDigest

/** Fixed first-party HTML metadata protocol, not a generic scraper. */
class HtmlCatalogSource internal constructor(base: String, transport: SourceTransport) :
    ParsedAnimeHttpSource(base, transport) {
    constructor(base: String) : this(base, HttpsSourceTransport(base))
    private val directory = SourceUrlPolicy.base(baseUrl)
    override val name = "HTTPS HTML catalog"
    override val lang = ""
    override val id = (ByteBuffer.wrap(MessageDigest.getInstance("SHA-256")
        .digest(("html:" + baseUrl).toByteArray(Charsets.UTF_8))).long and Long.MAX_VALUE).coerceAtLeast(1L)

    private val root = "main[data-catalog-version=1]"
    private val titles = "$root > article[data-title-id]"
    private val identifier = Regex("[A-Za-z0-9_.-]{1,100}")

    private fun id(value: String): String = value.also {
        require(identifier.matches(it) && it !in listOf(".", "..")) { "Invalid catalog identifier" }
    }

    private fun titlePath(anime: SAnime, episodes: Boolean): HttpUrl =
        directory.newBuilder().addPathSegment("titles").addPathSegment(id(anime.url)).apply {
            if (episodes) addPathSegment("episodes")
        }.build()

    override fun popularAnimeRequest(page: Int) =
        directory.newBuilder().addPathSegment("popular").addQueryParameter("page", page.toString()).build()
    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList) =
        directory.newBuilder().addPathSegment("search").addQueryParameter("q", query)
            .addQueryParameter("page", page.toString()).build()
    override fun animeDetailsRequest(anime: SAnime) = titlePath(anime, false)
    override fun episodeListRequest(anime: SAnime) = titlePath(anime, true)

    override fun validateDocument(document: Document) {
        val main = document.select(root).single()
        require(!main.hasAttr("data-next-page") || main.attr("data-next-page") in listOf("true", "false"))
    }
    override fun popularAnimeSelector() = titles
    override fun searchAnimeSelector() = titles
    override fun popularAnimeNextPageSelector() = "$root[data-next-page=true]"
    override fun searchAnimeNextPageSelector() = popularAnimeNextPageSelector()
    override fun popularAnimeFromElement(element: Element): SAnime = SAnime.create().apply {
        url = id(element.attr("data-title-id"))
        title = requireNotNull(element.selectFirst("h2[data-title]")).text().trim()
        require(title.length in 1..200)
        description = element.selectFirst("p[data-description]")?.text()?.take(2000)
    }
    override fun searchAnimeFromElement(element: Element) = popularAnimeFromElement(element)
    override fun animeDetailsParse(document: Document) =
        popularAnimeFromElement(document.select(titles).single())
    override fun episodeListSelector() = "$titles > ul[data-episodes] > li[data-episode-id]"
    override fun episodeFromElement(element: Element): SEpisode = SEpisode.create().apply {
        url = id(element.attr("data-episode-id"))
        name = element.text().trim()
        require(name.length in 1..200)
        episode_number = if (element.hasAttr("data-number")) {
            requireNotNull(element.attr("data-number").toFloatOrNull()).also { require(it.isFinite()) }
        } else -1f
        if (element.hasAttr("data-video")) {
            require(element.attr("data-video") == "mp4") { "Unsupported video hint" }
            memo = JsonObject(mapOf("nimiDirectMp4" to JsonPrimitive(true)))
        }
    }
}
