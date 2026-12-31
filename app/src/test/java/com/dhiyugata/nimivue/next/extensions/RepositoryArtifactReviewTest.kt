package com.dhiyugata.nimivue.next.extensions

import com.dhiyugata.nimivue.next.network.RepositoryEntry
import com.dhiyugata.nimivue.next.network.RepositoryPreview
import com.dhiyugata.nimivue.next.source.SignatureVerification
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class RepositoryArtifactReviewTest {
    private val signer = "a".repeat(64)
    private val digest = "b".repeat(64)
    private val entry = RepositoryEntry("Controlled fixture", "example.source.fixture", 7,
        "7.0", digest, "SAFE")
    private val preview = RepositoryPreview("https://example.org/index.pb", "Fixture", signer,
        listOf(entry))
    private val report = ArchiveReport(entry.packageName, entry.versionName, entry.versionCode,
        listOf(signer), 17, Assessment.METADATA_MATCH, digest,
        ApkSignatureEvidence(SignatureVerification.VERIFIED, setOf(signer)), File("controlled-fixture.apk"))

    @Test fun exactMatchRequiresAllFields() {
        assertEquals(RepositoryMatch.EXACT_MATCH, RepositoryArtifactReview.evaluate(report, preview))
        assertEquals(RepositoryMatch.MISMATCH, RepositoryArtifactReview.evaluate(report.copy(versionCode = 8), preview))
        assertEquals(RepositoryMatch.MISMATCH, RepositoryArtifactReview.evaluate(report.copy(sha256 = "c".repeat(64)), preview))
        assertEquals(RepositoryMatch.MISMATCH, RepositoryArtifactReview.evaluate(report, preview.copy(claimedFingerprint = "c".repeat(64))))
        assertEquals(RepositoryMatch.MISMATCH, RepositoryArtifactReview.evaluate(report, preview.copy(entries = listOf(entry, entry))))
    }

    @Test fun unavailableEvidenceNeverMatches() {
        assertEquals(RepositoryMatch.NO_PREVIEW, RepositoryArtifactReview.evaluate(report, null))
        assertEquals(RepositoryMatch.NOT_LISTED, RepositoryArtifactReview.evaluate(report, preview.copy(entries = emptyList())))
        assertEquals(RepositoryMatch.MISSING_DIGEST, RepositoryArtifactReview.evaluate(report,
            preview.copy(entries = listOf(entry.copy(artifactSha256 = null)))))
        assertEquals(RepositoryMatch.INELIGIBLE, RepositoryArtifactReview.evaluate(
            report.copy(signature = ApkSignatureEvidence(SignatureVerification.FAILED)), preview))
        assertEquals(RepositoryMatch.INELIGIBLE, RepositoryArtifactReview.evaluate(
            report.copy(reportedSignerSha256 = emptyList()), preview))
        assertEquals(RepositoryMatch.INELIGIBLE, RepositoryArtifactReview.evaluate(
            report.copy(assessment = Assessment.NOT_EXTENSION), preview))
    }
}
