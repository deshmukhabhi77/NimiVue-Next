package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.network.CatalogVideoTarget
import com.dhiyugata.nimivue.next.network.ScopedMediaNetwork
import com.dhiyugata.nimivue.next.network.SourceTransport
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test

class CatalogVideoTargetTest {
    private val base = "https://example.org/catalog/"
    private val profile = CatalogProfile.create(base, CatalogFormat.JSON)
    private val title = SAnime.create().apply { url = "one"; title = "Original fixture" }
    private val episode = SEpisode.create().apply { url = "e1"; name = "Episode 1" }

    @Test fun onlyAdvertisedEpisodesProduceFixedTargets() {
        assertNull(CatalogVideoTarget.advertised(profile, title, episode))
        episode.memo = JsonObject(mapOf("nimiDirectMp4" to JsonPrimitive(true)))
        val target = checkNotNull(CatalogVideoTarget.advertised(profile, title, episode))
        assertEquals(base + "titles/one/episodes/e1/video.mp4", target.url.toString())
        for (unsafe in listOf("../x", ".", "..", "https://other.example.org", "a%2Fb")) {
            episode.url = unsafe
            assertNull(CatalogVideoTarget.advertised(profile, title, episode))
        }
    }

    @Test fun scopedMediaAllowsOnlyExactGetAndMp4Responses() {
        val target = CatalogVideoTarget.create(base, "one", "e1")
        val allowed = Request.Builder().url(target.url).header("Range", "bytes=256-").get().build()
        assertTrue(ScopedMediaNetwork.allows(target, allowed))
        for (bad in listOf(
            allowed.newBuilder().url("https://other.example.org/video.mp4").build(),
            allowed.newBuilder().url(target.url.newBuilder().addQueryParameter("token", "x").build()).build(),
            allowed.newBuilder().header("Cookie", "secret").build(),
            allowed.newBuilder().header("Authorization", "Bearer secret").build(),
            allowed.newBuilder().head().build(),
        )) assertFalse(ScopedMediaNetwork.allows(target, bad))
        assertTrue(ScopedMediaNetwork.acceptsResponse("video/mp4", null, 200))
        assertTrue(ScopedMediaNetwork.acceptsResponse("video/mp4", "identity", 206))
        assertFalse(ScopedMediaNetwork.acceptsResponse("text/html", null, 200))
        assertFalse(ScopedMediaNetwork.acceptsResponse("video/mp4", "gzip", 200))
        assertFalse(ScopedMediaNetwork.acceptsResponse("video/mp4", null, 302))
        val network = ScopedMediaNetwork(target)
        network.close()
        assertTrue(network.calls.newCall(allowed).isCanceled())
    }

    @Test fun jsonAndHtmlAvailabilityHintsReachThePlayerContract() = runBlocking {
        val json = """{"version":1,"titles":[{"id":"one","title":"Fixture","episodes":[{"id":"e1","name":"First","mp4":true}]}]}"""
        val html = """<main data-catalog-version="1"><article data-title-id="one">
            <h2 data-title>Fixture</h2><ul data-episodes><li data-episode-id="e1" data-video="mp4">First</li></ul>
            </article></main>"""
        val jsonSource = HttpCatalogSource(base, SourceTransport { json.toByteArray() })
        val htmlSource = HtmlCatalogSource(base, SourceTransport { html.toByteArray() })
        assertNotNull(CatalogVideoTarget.advertised(profile, title, jsonSource.getEpisodeList(title).single()))
        assertNotNull(CatalogVideoTarget.advertised(CatalogProfile.create(base, CatalogFormat.HTML), title,
            htmlSource.getEpisodeList(title).single()))
    }
}
