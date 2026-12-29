package com.dhiyugata.nimivue.next.extensions

import com.dhiyugata.nimivue.next.source.SignatureVerification
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkSignatureInspectorTest {
    @get:Rule val temp = TemporaryFolder()

    private fun builtApk(): File {
        val path = requireNotNull(System.getProperty("nimivue.test.apk"))
        return File(path).also { assertTrue("Signed debug fixture is missing", it.isFile) }
    }

    @Test fun genuineDebugApkVerifies() {
        val evidence = ApkSignatureInspector.verify(builtApk())
        assertEquals(SignatureVerification.VERIFIED, evidence.verification)
        assertEquals(1, evidence.signerSha256.size)
        assertTrue(evidence.signerSha256.single().matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun modifiedAndMalformedApksFailClosed() {
        val original = builtApk().readBytes()
        original[0] = (original[0].toInt() xor 1).toByte()
        val changed = temp.newFile("tampered.apk").apply { writeBytes(original) }
        val malformed = temp.newFile("malformed.apk").apply { writeText("not an APK") }
        for (file in listOf(changed, malformed)) {
            val evidence = ApkSignatureInspector.verify(file)
            assertEquals(SignatureVerification.FAILED, evidence.verification)
            assertTrue(evidence.signerSha256.isEmpty())
        }
    }
}
