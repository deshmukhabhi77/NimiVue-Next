package com.dhiyugata.nimivue.next.source

/** An archive metadata report alone is never a verified artifact. */
data class ExtensionIdentity(
    val packageName: String,
    val versionCode: Long,
    val sha256: String,
    val signerSha256: Set<String>,
)

enum class SignatureVerification { NOT_VERIFIED, FAILED, VERIFIED }
enum class ReviewDecision { REJECTED, NEEDS_REVIEW, IDENTITY_MATCH }

object ArtifactReviewPolicy {
    private val sha256 = Regex("[0-9a-f]{64}")
    private val packageName = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    private fun valid(identity: ExtensionIdentity): Boolean =
        packageName.matches(identity.packageName) &&
            identity.versionCode > 0 && sha256.matches(identity.sha256) &&
            identity.signerSha256.isNotEmpty() && identity.signerSha256.all(sha256::matches)

    /** Match an independently verified exact artifact with a user-reviewed record.
     * A match is NOT permission to execute or install the APK.
     */
    fun evaluate(
        observed: ExtensionIdentity,
        signatureVerification: SignatureVerification,
        reviewed: ExtensionIdentity?,
    ): ReviewDecision {
        if (signatureVerification != SignatureVerification.VERIFIED || !valid(observed)) {
            return ReviewDecision.REJECTED
        }
        if (reviewed == null) return ReviewDecision.NEEDS_REVIEW
        if (!valid(reviewed) || observed != reviewed) return ReviewDecision.REJECTED
        return ReviewDecision.IDENTITY_MATCH
    }
}
