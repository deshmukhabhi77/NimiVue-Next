package com.dhiyugata.nimivue.next.source

import eu.kanade.tachiyomi.animesource.model.*
import org.junit.Assert.*
import org.junit.Test

class SourceContractTest {
    private val sample = """{"version":1,"titles":[{"id":"example","title":"Sample title","episodes":[{"id":"e1","name":"First example","number":1}]}]}"""
    @Test fun localCatalogSearchesAndReturnsEpisodes() {
        val catalog = LocalCatalog.parse(sample)
        assertEquals("Sample title", catalog.search("SAMPLE").animes.single().title)
        assertEquals(1f, catalog.episodes("example").single().episode_number, 0f)
        assertTrue(catalog.search("missing").animes.isEmpty())
        assertTrue(catalog.episodes("missing").isEmpty())
    }
    @Test fun resultModelsAreIndependentCopies() {
        val catalog = LocalCatalog.parse(sample)
        catalog.search("").animes.single().title = "Changed"
        catalog.episodes("example").single().name = "Changed"
        assertEquals("Sample title", catalog.search("").animes.single().title)
        assertEquals("First example", catalog.episodes("example").single().name)
    }
    @Test(expected = IllegalArgumentException::class)
    fun unsupportedVersionRejected() { LocalCatalog.parse(sample.replace("\"version\":1", "\"version\":2")) }
    @Test(expected = IllegalArgumentException::class)
    fun duplicateTitlesRejected() {
        LocalCatalog.parse("""{"version":1,"titles":[{"id":"same","title":"One"},{"id":"same","title":"Two"}]}""")
    }
    @Test fun apiModelPropertiesAndDefaults() {
        val anime = SAnime.create().apply { title = "Name"; url = "id"; genre = "A, B, A" }
        assertEquals(SAnime.UNKNOWN, anime.status)
        assertEquals(FetchType.Episodes, anime.fetch_type)
        assertEquals(listOf("A", "B"), anime.getGenres())
        assertEquals("Name", anime.copy().title)
        assertFalse(AnimesPage(listOf(anime), false).hasNextPage)
    }
    @Test fun exactArtifactIdentityRequired() {
        val identity = ExtensionIdentity("org.example.extension", 1, "a".repeat(64), setOf("b".repeat(64)))
        assertEquals(ReviewDecision.REJECTED, ArtifactReviewPolicy.evaluate(identity, SignatureVerification.NOT_VERIFIED, identity))
        assertEquals(ReviewDecision.NEEDS_REVIEW, ArtifactReviewPolicy.evaluate(identity, SignatureVerification.VERIFIED, null))
        assertEquals(ReviewDecision.IDENTITY_MATCH, ArtifactReviewPolicy.evaluate(identity, SignatureVerification.VERIFIED, identity))
        assertEquals(ReviewDecision.REJECTED, ArtifactReviewPolicy.evaluate(identity, SignatureVerification.VERIFIED, identity.copy(versionCode = 2)))
        assertEquals(ReviewDecision.REJECTED, ArtifactReviewPolicy.evaluate(identity, SignatureVerification.VERIFIED, identity.copy(sha256 = "c".repeat(64))))
        assertEquals(ReviewDecision.REJECTED, ArtifactReviewPolicy.evaluate(identity, SignatureVerification.VERIFIED, identity.copy(signerSha256 = setOf("d".repeat(64)))))
    }
}
