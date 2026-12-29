package com.dhiyugata.nimivue.next.extensions

import com.dhiyugata.nimivue.next.network.RepositoryPreview
import com.dhiyugata.nimivue.next.source.ArtifactReviewPolicy
import com.dhiyugata.nimivue.next.source.ExtensionIdentity
import com.dhiyugata.nimivue.next.source.ReviewDecision
import com.dhiyugata.nimivue.next.source.SignatureVerification

enum class RepositoryMatch {
    INELIGIBLE, NO_PREVIEW, NOT_LISTED, MISSING_DIGEST, MISMATCH, EXACT_MATCH
}

/** Compare verified bytes to the currently reviewed index; a match never grants execution. */
object RepositoryArtifactReview {
    fun evaluate(report: ArchiveReport, preview: RepositoryPreview?): RepositoryMatch {
        val observed = ExtensionIdentity(report.packageName, report.versionCode, report.sha256,
            report.signature.signerSha256)
        if (report.assessment != Assessment.METADATA_MATCH ||
            report.signature.signerSha256 != report.reportedSignerSha256.toSet() ||
            ArtifactReviewPolicy.evaluate(observed, report.signature.verification, null) != ReviewDecision.NEEDS_REVIEW
        ) return RepositoryMatch.INELIGIBLE
        if (preview == null) return RepositoryMatch.NO_PREVIEW
        val matches = preview.entries.filter { it.packageName == report.packageName }
        if (matches.isEmpty()) return RepositoryMatch.NOT_LISTED
        if (matches.size != 1) return RepositoryMatch.MISMATCH
        val entry = matches.single()
        val digest = entry.artifactSha256 ?: return RepositoryMatch.MISSING_DIGEST
        val expected = ExtensionIdentity(entry.packageName, entry.versionCode, digest,
            setOf(preview.claimedFingerprint))
        return if (ArtifactReviewPolicy.evaluate(observed, SignatureVerification.VERIFIED,
                expected) == ReviewDecision.IDENTITY_MATCH) RepositoryMatch.EXACT_MATCH
        else RepositoryMatch.MISMATCH
    }
}
