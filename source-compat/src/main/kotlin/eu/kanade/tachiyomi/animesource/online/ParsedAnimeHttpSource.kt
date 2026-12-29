package eu.kanade.tachiyomi.animesource.online

import com.dhiyugata.nimivue.next.network.SourceTransport
import eu.kanade.tachiyomi.animesource.model.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * Original bounded HTML parsing adapter for compiled first-party sources.
 * Reference-shaped selector hooks, not the complete upstream binary interface.
 */
abstract class ParsedAnimeHttpSource protected constructor(base: String, transport: SourceTransport) :
    AnimeHttpSource(base, transport) {
    protected abstract fun popularAnimeSelector(): String
    protected abstract fun popularAnimeFromElement(element: Element): SAnime
    protected abstract fun popularAnimeNextPageSelector(): String?
    protected abstract fun searchAnimeSelector(): String
    protected abstract fun searchAnimeFromElement(element: Element): SAnime
    protected abstract fun searchAnimeNextPageSelector(): String?
    protected abstract fun animeDetailsParse(document: Document): SAnime
    protected abstract fun episodeListSelector(): String
    protected abstract fun episodeFromElement(element: Element): SEpisode
    protected abstract fun validateDocument(document: Document)

    private fun document(bytes: ByteArray): Document =
        Jsoup.parse(bytes.toString(Charsets.UTF_8), baseUrl).also(::validateDocument)

    private fun page(document: Document, selector: String, next: String?, mapper: (Element) -> SAnime): AnimesPage {
        val elements = document.select(selector)
        require(elements.size <= 300)
        val titles = elements.map(mapper)
        require(titles.distinctBy { it.url }.size == titles.size) { "Duplicate title ID" }
        return AnimesPage(titles, next?.let { document.selectFirst(it) != null } ?: false)
    }

    final override fun popularAnimeParse(bytes: ByteArray): AnimesPage =
        page(document(bytes), popularAnimeSelector(), popularAnimeNextPageSelector(), ::popularAnimeFromElement)

    final override fun searchAnimeParse(bytes: ByteArray): AnimesPage =
        page(document(bytes), searchAnimeSelector(), searchAnimeNextPageSelector(), ::searchAnimeFromElement)

    final override fun animeDetailsParse(bytes: ByteArray, anime: SAnime): SAnime =
        animeDetailsParse(document(bytes)).also {
            require(it.url == anime.url) { "Wrong title identity" }
            it.initialized = true
        }

    final override fun episodeListParse(bytes: ByteArray, anime: SAnime): List<SEpisode> {
        val parsed = document(bytes)
        require(animeDetailsParse(parsed).url == anime.url) { "Wrong title identity" }
        val elements = parsed.select(episodeListSelector())
        require(elements.size <= 250)
        return elements.map(::episodeFromElement).also { episodes ->
            require(episodes.distinctBy { it.url }.size == episodes.size) { "Duplicate episode ID" }
        }
    }
}
