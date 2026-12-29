package com.dhiyugata.nimivue.next.extensions

import com.android.apksig.ApkVerifier
import com.dhiyugata.nimivue.next.source.SignatureVerification
import java.io.File
import java.security.MessageDigest

data class ApkSignatureEvidence(
    val verification: SignatureVerification,
    val signerSha256: Set<String> = emptySet(),
)

/** Verifies the private, bounded snapshot; no extraction or code execution. */
object ApkSignatureInspector {
    fun verify(file: File): ApkSignatureEvidence {
        if (!file.isFile || file.length() !in 1L..(64L * 1024 * 1024)) return failed()
        return try {
            val result = ApkVerifier.Builder(file)
                .setMinCheckedPlatformVersion(26)
                .build().verify()
            if (!result.isVerified || !(result.isVerifiedUsingV2Scheme || result.isVerifiedUsingV3Scheme)) {
                return failed()
            }
            val signers = result.signerCertificates.map { certificate ->
                MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
                    .joinToString("") { "%02x".format(it.toInt() and 255) }
            }.toSet()
            if (signers.isEmpty()) failed() else ApkSignatureEvidence(SignatureVerification.VERIFIED, signers)
        } catch (_: Exception) {
            failed()
        } catch (_: LinkageError) {
            // If a device cannot run the verifier, never claim successful verification.
            failed()
        }
    }

    private fun failed() = ApkSignatureEvidence(SignatureVerification.FAILED)
}
