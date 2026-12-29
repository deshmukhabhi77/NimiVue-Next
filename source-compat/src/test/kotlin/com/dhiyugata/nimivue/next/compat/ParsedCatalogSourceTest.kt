package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.network.SourceTransport
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.PreferenceScreen
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.preferenceKey
import eu.kanade.tachiyomi.animesource.sourcePreferences
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class ParsedCatalogSourceTest {
    private val base = "https://example.org/catalog/"
    private val page = """<main data-catalog-version="1" data-next-page="true">
        <article data-title-id="one"><h2 data-title>Original fixture</h2></article>
        </main>"""
    private val details = """<main data-catalog-version="1">
        <article data-title-id="one"><h2 data-title>Original fixture</h2>
          <p data-description>Original sample</p>
          <script>throw new Error("never executed")</script>
          <a href="https://elsewhere.example.org/ignored">Ignored link</a>
        </article></main>"""
    private val episodes = """<main data-catalog-version="1">
        <article data-title-id="one"><h2 data-title>Original fixture</h2>
          <ul data-episodes><li data-episode-id="e1" data-number="1">First episode</li></ul>
        </article></main>"""

    @Test fun parsedSourceFlowUsesOnlyExpectedScopedRoutes() = runBlocking {
        val paths = mutableListOf<String>()
        val source = HtmlCatalogSource(base, SourceTransport { url ->
            paths.add(url.encodedPath)
            when (url.encodedPath) {
                "/catalog/popular" -> page
                "/catalog/search" -> {
                    assertEquals("original & ?", url.queryParameter("q"))
                    page
                }
                "/catalog/titles/one" -> details
                "/catalog/titles/one/episodes" -> episodes
                else -> error("Unexpected request")
            }.toByteArray()
        })
        assertTrue(source.getPopularAnime(1).hasNextPage)
        val title = source.getSearchAnime(2, "original & ?", AnimeFilterList()).animes.single()
        val update = source.getAnimeEpisodeUpdate(title, emptyList(), true, true)
        assertEquals("Original sample", update.anime.description)
        assertEquals("First episode", update.episodes.single().name)
        assertEquals(1f, update.episodes.single().episode_number, 0f)
        assertEquals(listOf("/catalog/popular", "/catalog/search", "/catalog/titles/one",
            "/catalog/titles/one/episodes"), paths)
    }

    @Test fun invalidProtocolDuplicateIdsWrongIdentityAndInvalidNumbersAreRejected() = runBlocking {
        val duplicated = page.replace("</main>", "<article data-title-id='one'><h2 data-title>Duplicate</h2></article></main>")
        for (invalid in listOf("<html>not a catalog</html>", duplicated,
            page.replace("data-next-page=\"true\"", "data-next-page=\"maybe\""))) {
            val source = HtmlCatalogSource(base, SourceTransport { invalid.toByteArray() })
            try { source.getPopularAnime(1); fail("Invalid catalog accepted") }
            catch (_: IllegalArgumentException) {}
            catch (_: NoSuchElementException) {}
        }
        val title = SAnime.create().apply { url = "one"; title = "Fixture" }
        val wrong = HtmlCatalogSource(base, SourceTransport { details.replace("data-title-id=\"one\"", "data-title-id=\"two\"").toByteArray() })
        try { wrong.getAnimeDetails(title); fail("Wrong identity accepted") } catch (_: IllegalArgumentException) {}
        val badNumber = HtmlCatalogSource(base, SourceTransport { episodes.replace("data-number=\"1\"", "data-number=\"NaN\"").toByteArray() })
        try { badNumber.getEpisodeList(title); fail("Nonfinite episode number accepted") } catch (_: IllegalArgumentException) {}
    }

    @Test fun sourceFormatsHaveDistinctIdsAndProfileRejectsSecrets() {
        val json = BuiltInSourceHost.remote(CatalogProfile.create(base, CatalogFormat.JSON))
        val html = BuiltInSourceHost.remote(CatalogProfile.create(base, CatalogFormat.HTML))
        assertTrue(json is HttpCatalogSource)
        assertTrue(html is HtmlCatalogSource)
        assertNotEquals(json.id, html.id)
        assertEquals(base, CatalogProfile.create("  $base  ", CatalogFormat.HTML).baseUrl)
        try { CatalogProfile.create("https://user:pw@example.org/catalog/", CatalogFormat.HTML); fail("Accepted credentials") }
        catch (_: IllegalArgumentException) {}
    }

    @Test fun networkHelperChecksScopeBeforeCallingTransport() = runBlocking {
        var calls = 0
        val helper = NetworkHelper(base, SourceTransport { calls++; byteArrayOf(1) })
        try { helper.fetch("https://other.example.org/catalog/popular".toHttpUrl()); fail("Scope bypass") }
        catch (_: IllegalArgumentException) {}
        assertEquals(0, calls)
        assertArrayEquals(byteArrayOf(1), helper.fetch("https://example.org/catalog/popular?page=1".toHttpUrl()))
        assertEquals(1, calls)
    }

    @Test fun configurationContractDoesNotExposeGlobalPreferences() {
        val delegate = HtmlCatalogSource(base, SourceTransport { page.toByteArray() })
        val configured = object : ConfigurableAnimeSource, AnimeSource by delegate {
            override fun setupPreferenceScreen(screen: PreferenceScreen) = Unit
        }
        assertEquals("source_${delegate.id}", configured.preferenceKey())
        try { configured.sourcePreferences(); fail("Unexpected global preference access") }
        catch (_: UnsupportedOperationException) {}
    }
}
