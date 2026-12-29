package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.source.LocalCatalog
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.*
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import rx.Observable
import rx.subscriptions.Subscriptions
import java.util.concurrent.atomic.AtomicBoolean

class SourceCompatibilityTest {
    private val sample = """{"version":1,"titles":[{"id":"one","title":"Own video","episodes":[{"id":"e1","name":"Episode 1","number":1}]}]}"""
    private fun fixture(): AnimeSource = LocalCatalogueFactory(LocalCatalog.parse(sample)).createSources().single()

    @Test fun sourceFactoryAndSuspendCatalogue() = runBlocking {
        val source = fixture()
        assertTrue(source is AnimeCatalogueSource)
        val title = source.getSearchAnime(1, "own", AnimeFilterList()).animes.single()
        assertEquals("Own video", title.title)
        assertTrue(source.getPopularAnime(2).animes.isEmpty())
        val episodes = source.getAnimeEpisodeUpdate(title, emptyList(), true, true).episodes
        assertEquals("Episode 1", episodes.single().name)
    }

    @Test fun builtInHostRoutesLocalSource() = runBlocking {
        val source = BuiltInSourceHost.local(LocalCatalog.parse(sample))
        assertEquals(BuiltInSourceHost.LOCAL_ID, source.id)
        val title = source.getSearchAnime(1, "own", AnimeFilterList()).animes.single()
        assertEquals("Own video", title.title)
        assertEquals("Episode 1", source.getEpisodeList(title).single().name)
    }

    @Test fun noRelatedOrPlaybackByDefault() = runBlocking {
        val source = fixture()
        assertFalse(source.supportsRelatedAnime)
        val episode = SEpisode.create().apply { url = "e1"; name = "Episode" }
        try { source.getHosterList(episode); fail("Unexpected hoster access") }
        catch (_: UnsupportedOperationException) { /* expected */ }
    }

    @Test fun cancellationUnsubscribes() = runBlocking {
        val cancelled = AtomicBoolean(false)
        val never = Observable.never<String>().doOnSubscribe { }.doOnUnsubscribe { cancelled.set(true) }
        try { withTimeout(100) { never.awaitOne() }; fail("Unexpected completion") }
        catch (_: TimeoutCancellationException) { }
        assertTrue(cancelled.get())
    }

    @Test fun rxRejectsMultipleValues() = runBlocking {
        try { Observable.just("a", "b").awaitOne(); fail("Expected one result only") }
        catch (_: IllegalArgumentException) { }
    }

    @Test @Suppress("DEPRECATION")
    fun legacyModelAndMetadataOnly() {
        val video = Video(url = "page", quality = "720p", videoUrl = "content://example/video", headers = null,
            subtitleTracks = emptyList(), audioTracks = emptyList())
        assertEquals("page", video.url)
        assertEquals("720p", video.quality)
        assertFalse(video.usesHttpServer())
        assertEquals("content://example/video", video.videoUrl)
        val host = Hoster("host", "Local", listOf(video), "", false)
        assertEquals(video, host.videoList!!.single())
    }

    @Test fun declaredJvmTypesPresent() {
        val method = AnimeSource::class.java.methods.first { it.name == "getSearchAnime" }
        assertEquals(listOf(Int::class.javaPrimitiveType, String::class.java, AnimeFilterList::class.java,
            kotlin.coroutines.Continuation::class.java), method.parameterTypes.toList())
        val constructorSizes = Video::class.java.declaredConstructors.map { it.parameterCount }.toSet()
        assertTrue(constructorSizes.containsAll(listOf(5, 6, 14, 15)))
        assertTrue(Hoster::class.java.declaredConstructors.any { it.parameterCount == 5 })
    }
}
