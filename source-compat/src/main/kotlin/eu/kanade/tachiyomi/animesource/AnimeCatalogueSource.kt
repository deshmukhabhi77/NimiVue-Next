package eu.kanade.tachiyomi.animesource

import com.dhiyugata.nimivue.next.compat.awaitOne
import eu.kanade.tachiyomi.animesource.model.*
import rx.Observable

@Suppress("DEPRECATION")
interface AnimeCatalogueSource : AnimeSource {
    override val lang: String
    override suspend fun getPopularAnime(page: Int) = fetchPopularAnime(page).awaitOne()
    override suspend fun getLatestUpdates(page: Int) = fetchLatestUpdates(page).awaitOne()
    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList) =
        fetchSearchAnime(page, query, filters).awaitOne()
    override suspend fun getAnimeEpisodeUpdate(anime: SAnime, episodes: List<SEpisode>,
        fetchDetails: Boolean, fetchEpisodes: Boolean): SAnimeEpisodeUpdate =
        SAnimeEpisodeUpdate(if (fetchDetails) getAnimeDetails(anime) else anime,
            if (fetchEpisodes) getEpisodeList(anime) else episodes)
    override suspend fun getAnimeSeasonUpdate(anime: SAnime, seasons: List<SAnime>,
        fetchDetails: Boolean, fetchSeasons: Boolean): SAnimeSeasonUpdate =
        SAnimeSeasonUpdate(if (fetchDetails) getAnimeDetails(anime) else anime,
            if (fetchSeasons) getSeasonList(anime) else seasons)
    override suspend fun getRelatedAnimeList(anime: SAnime): List<AnimeRelation> =
        throw UnsupportedOperationException("Related titles not supported")
    // Unlike the circular reference defaults, fail explicitly unless a concrete source implements them.
    override suspend fun getHosterList(episode: SEpisode): List<Hoster> =
        throw UnsupportedOperationException("No hoster adapter")
    override suspend fun getVideoList(hoster: Hoster): List<Video> =
        throw UnsupportedOperationException("No playback adapter")
    @Deprecated("Use suspend API")
    fun fetchPopularAnime(page: Int): Observable<AnimesPage>
    @Deprecated("Use suspend API")
    fun fetchSearchAnime(page: Int, query: String, filters: AnimeFilterList): Observable<AnimesPage>
    @Deprecated("Use suspend API")
    fun fetchLatestUpdates(page: Int): Observable<AnimesPage>
}
