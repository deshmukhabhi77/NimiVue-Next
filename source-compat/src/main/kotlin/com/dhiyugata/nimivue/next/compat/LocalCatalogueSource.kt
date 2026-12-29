package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.source.LocalCatalog
import com.dhiyugata.nimivue.next.source.NimiCatalog
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.AnimeSourceFactory
import eu.kanade.tachiyomi.animesource.model.*
import rx.Observable

/** Only first-party, imported local metadata. No external classes are initialized. */
class LocalCatalogueSource(private val catalog: LocalCatalog) : AnimeCatalogueSource, NimiCatalog by catalog {
    override val id: Long = BuiltInSourceHost.LOCAL_ID
    override val name: String = "Local catalog"
    override val lang: String = ""
    override val supportsLatest = false
    private fun localPage(page: Int, query: String): AnimesPage {
        require(page >= 1)
        return if (page == 1) search(query) else AnimesPage(emptyList(), false)
    }
    @Suppress("DEPRECATION")
    override fun fetchPopularAnime(page: Int): Observable<AnimesPage> =
        Observable.fromCallable { localPage(page, "") }
    @Suppress("DEPRECATION")
    override fun fetchSearchAnime(page: Int, query: String, filters: AnimeFilterList): Observable<AnimesPage> =
        Observable.fromCallable {
            require(filters.isEmpty()) { "Local source does not support extension filters" }
            localPage(page, query)
        }
    @Suppress("DEPRECATION")
    override fun fetchLatestUpdates(page: Int): Observable<AnimesPage> =
        Observable.error(UnsupportedOperationException("No latest feed"))
    @Suppress("DEPRECATION")
    override suspend fun getAnimeDetails(anime: SAnime): SAnime =
        search("").animes.firstOrNull { it.url == anime.url } ?: throw NoSuchElementException("Unknown title")
    @Suppress("DEPRECATION")
    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = episodes(anime.url)
}
class LocalCatalogueFactory(private val catalog: LocalCatalog) : AnimeSourceFactory {
    override fun createSources(): List<AnimeSource> = listOf(LocalCatalogueSource(catalog))
}
