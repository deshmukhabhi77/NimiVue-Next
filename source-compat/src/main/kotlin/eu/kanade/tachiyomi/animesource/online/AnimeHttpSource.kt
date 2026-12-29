package eu.kanade.tachiyomi.animesource.online

import com.dhiyugata.nimivue.next.compat.suspendSingle
import com.dhiyugata.nimivue.next.network.HttpsSourceTransport
import com.dhiyugata.nimivue.next.network.SourceTransport
import com.dhiyugata.nimivue.next.network.SourceUrlPolicy
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import rx.Observable

/**
 * Original, limited HTTP source contract shaped around the reference request/parse hooks.
 * Only compiled sources use this contract. No general client, DI binding or external APK ABI yet.
 */
@Suppress("DEPRECATION")
abstract class AnimeHttpSource protected constructor(
    base: String,
    private val transport: SourceTransport,
) : AnimeCatalogueSource {
    private val scope = SourceUrlPolicy.base(base)
    val baseUrl: String = scope.toString()
    open val versionId: Int = 1
    open fun getHomeUrl(): String = baseUrl
    override val supportsLatest: Boolean = false

    protected abstract fun popularAnimeRequest(page: Int): HttpUrl
    protected abstract fun popularAnimeParse(bytes: ByteArray): AnimesPage
    protected abstract fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): HttpUrl
    protected abstract fun searchAnimeParse(bytes: ByteArray): AnimesPage
    protected abstract fun animeDetailsRequest(anime: SAnime): HttpUrl
    protected abstract fun animeDetailsParse(bytes: ByteArray, anime: SAnime): SAnime
    protected abstract fun episodeListRequest(anime: SAnime): HttpUrl
    protected abstract fun episodeListParse(bytes: ByteArray, anime: SAnime): List<SEpisode>

    private suspend fun <T> request(url: HttpUrl, parse: (ByteArray) -> T): T {
        SourceUrlPolicy.validate(scope, url)
        val body = transport.fetch(url)
        require(body.size <= HttpsSourceTransport.MAX_BYTES) { "Catalog response too large" }
        return withContext(Dispatchers.Default) { parse(body) }
    }

    override suspend fun getPopularAnime(page: Int): AnimesPage {
        require(page in 1..100)
        return request(popularAnimeRequest(page), ::popularAnimeParse)
    }
    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage {
        require(page in 1..100 && query.length <= 200 && filters.isEmpty())
        return request(searchAnimeRequest(page, query, filters), ::searchAnimeParse)
    }
    override suspend fun getAnimeDetails(anime: SAnime): SAnime =
        request(animeDetailsRequest(anime)) { animeDetailsParse(it, anime) }
    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> =
        request(episodeListRequest(anime)) { episodeListParse(it, anime) }

    override fun fetchPopularAnime(page: Int) = suspendSingle { getPopularAnime(page) }
    override fun fetchSearchAnime(page: Int, query: String, filters: AnimeFilterList) =
        suspendSingle { getSearchAnime(page, query, filters) }
    override fun fetchAnimeDetails(anime: SAnime) = suspendSingle { getAnimeDetails(anime) }
    override fun fetchEpisodeList(anime: SAnime) = suspendSingle { getEpisodeList(anime) }
    override fun fetchLatestUpdates(page: Int): Observable<AnimesPage> =
        Observable.error(UnsupportedOperationException("No latest catalog feed"))
}
