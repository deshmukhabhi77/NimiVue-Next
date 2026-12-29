package eu.kanade.tachiyomi.animesource

import eu.kanade.tachiyomi.animesource.model.*
import rx.Observable

/** Reference-compatible declarations. The default methods never perform remote I/O. */
interface AnimeSource {
    val id: Long
    val name: String
    val lang: String get() = ""
    val supportsLatest: Boolean
    fun getFilterList(): AnimeFilterList = AnimeFilterList()
    suspend fun getPopularAnime(page: Int): AnimesPage
    suspend fun getLatestUpdates(page: Int): AnimesPage
    suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage
    suspend fun getAnimeEpisodeUpdate(anime: SAnime, episodes: List<SEpisode>, fetchDetails: Boolean, fetchEpisodes: Boolean): SAnimeEpisodeUpdate
    suspend fun getAnimeSeasonUpdate(anime: SAnime, seasons: List<SAnime>, fetchDetails: Boolean, fetchSeasons: Boolean): SAnimeSeasonUpdate
    val supportsRelatedAnime: Boolean get() = false
    suspend fun getRelatedAnimeList(anime: SAnime): List<AnimeRelation>
    suspend fun getHosterList(episode: SEpisode): List<Hoster> = throw UnsupportedOperationException("No hoster adapter")
    suspend fun getVideoList(hoster: Hoster): List<Video> = throw UnsupportedOperationException("No playback adapter")
    @Deprecated("Use aggregate API")
    suspend fun getSeasonList(anime: SAnime): List<SAnime> = throw UnsupportedOperationException()
    @Deprecated("Use hoster API")
    suspend fun getVideoList(episode: SEpisode): List<Video> = throw UnsupportedOperationException()
    @Deprecated("Use aggregate API")
    fun fetchAnimeDetails(anime: SAnime): Observable<SAnime> = throw UnsupportedOperationException()
    @Deprecated("Use aggregate API")
    suspend fun getAnimeDetails(anime: SAnime): SAnime = throw UnsupportedOperationException()
    @Deprecated("Use aggregate API")
    suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = throw UnsupportedOperationException()
    @Deprecated("Use aggregate API")
    fun fetchEpisodeList(anime: SAnime): Observable<List<SEpisode>> = throw UnsupportedOperationException()
    @Deprecated("Use hoster API")
    fun fetchVideoList(episode: SEpisode): Observable<List<Video>> = throw UnsupportedOperationException()
}
