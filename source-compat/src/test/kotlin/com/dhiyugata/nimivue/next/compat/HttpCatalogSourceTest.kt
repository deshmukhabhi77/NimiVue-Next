package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.network.HttpsSourceTransport
import com.dhiyugata.nimivue.next.network.RepositoryTransport
import com.dhiyugata.nimivue.next.network.SourceTransport
import com.dhiyugata.nimivue.next.network.SourceUrlPolicy
import eu.kanade.tachiyomi.animesource.model.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

@Suppress("DEPRECATION")
class HttpCatalogSourceTest {
    private val base = "https://example.org/catalog/"
    private val page = """{"version":1,"hasNextPage":true,"titles":[{"id":"one","title":"Original fixture"}]}"""
    private val details = """{"version":1,"titles":[{"id":"one","title":"Original fixture","description":"Original test description"}]}"""
    private val episodes = """{"version":1,"titles":[{"id":"one","title":"Original fixture","episodes":[{"id":"e1","name":"First episode","number":1}]}]}"""

    @Test fun controlledSourceSearchDetailsEpisodesAndLegacyBridge() = runBlocking {
        val calls = mutableListOf<HttpUrl>()
        val source = HttpCatalogSource(base, SourceTransport { url ->
            calls.add(url)
            when (url.encodedPath) {
                "/catalog/search", "/catalog/popular" -> page
                "/catalog/titles/one" -> details
                "/catalog/titles/one/episodes" -> episodes
                else -> error("Unexpected fixture request")
            }.toByteArray()
        })
        assertTrue(source.getPopularAnime(1).hasNextPage)
        val result = source.getSearchAnime(2, "own & / ?", AnimeFilterList())
        assertEquals("own & / ?", calls[1].queryParameter("q"))
        assertEquals("2", calls[1].queryParameter("page"))
        val anime = result.animes.single()
        val update = source.getAnimeEpisodeUpdate(anime, emptyList(), true, true)
        assertEquals("Original test description", update.anime.description)
        assertTrue(update.anime.initialized)
        assertEquals("First episode", update.episodes.single().name)
        assertEquals("one", source.fetchSearchAnime(1, "x", AnimeFilterList()).awaitOne().animes.single().url)
        assertEquals(5, calls.size)
    }

    @Test fun rejectCrossOriginTraversalBadQueriesAndLargeResponses() = runBlocking {
        val scope = SourceUrlPolicy.base(base)
        for (url in listOf("https://elsewhere.example.org/catalog/search",
            "https://example.org/outside/search", "https://example.org/catalog/%2F",
            "https://example.org/catalog/search?token=secret", "https://example.org/catalog/search#fragment",
            "https://example.org/catalog/search?page=101", "https://example.org/catalog/search?q=a&q=b")) {
            try { SourceUrlPolicy.validate(scope, url.toHttpUrl()); fail("Allowed unsafe URL") }
            catch (_: IllegalArgumentException) {}
        }
        val large = ByteArray(HttpsSourceTransport.MAX_BYTES + 1)
        try { RepositoryTransport.readBounded(ByteArrayInputStream(large), HttpsSourceTransport.MAX_BYTES); fail("Allowed oversized stream") }
        catch (_: IOException) {}
        val source = HttpCatalogSource(base, SourceTransport { large })
        try { source.getPopularAnime(1); fail("Allowed oversized response") }
        catch (_: IllegalArgumentException) {}
    }

    @Test fun detailsRejectDifferentIdentityAndPathIsNotInterpretedAsUrl() = runBlocking {
        var calls = 0
        val source = HttpCatalogSource(base, SourceTransport {
            calls++
            details.replace("\"one\"", "\"other\"").toByteArray()
        })
        val anime = SAnime.create().apply { url = "one"; title = "Fixture" }
        try { source.getAnimeDetails(anime); fail("Accepted other title") } catch (_: IllegalArgumentException) {}
        anime.url = "https://elsewhere.example.org"
        try { source.getEpisodeList(anime); fail("Accepted URL as ID") } catch (_: IllegalArgumentException) {}
        assertEquals(1, calls)
    }

    @Test fun legacyUnsubscribeCancelsSourceRequest() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val source = HttpCatalogSource(base, SourceTransport {
            started.complete(Unit)
            try { awaitCancellation() } finally { cancelled.complete(Unit) }
        })
        val subscription = source.fetchPopularAnime(1).subscribe({ fail("Unexpected response") }, { fail("Unexpected error") })
        try {
            withTimeout(3000) { started.await() }
            subscription.unsubscribe()
            withTimeout(3000) { cancelled.await() }
        } finally { subscription.unsubscribe() }
    }
}
