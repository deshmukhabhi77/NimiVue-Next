package com.dhiyugata.nimivue.next.extensions

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class ArchiveReport(
    val packageName: String,
    val version: String,
    val versionCode: Long,
    val reportedSignerSha256: List<String>,
    val apiVersion: Int?,
    val assessment: Assessment,
    val sha256: String,
    val signature: ApkSignatureEvidence,
    val verifiedFile: File,
)

/** Reads and verifies a snapshot of the chosen local APK. Does not install, load, or trust it. */
class ArchiveInspector(private val context: Context) {
    @Suppress("DEPRECATION")
    suspend fun inspect(uri: Uri): ArchiveReport = withContext(Dispatchers.IO) {
        require(uri.scheme == "content") { "Select an APK through the system document picker." }
        val staging = File(context.cacheDir, "extension-review").apply { mkdirs() }
        staging.listFiles()?.filter { it.name.startsWith("extension-review-") }?.forEach { it.delete() }
        val file = File.createTempFile("extension-review-", ".apk", staging)
        var keepSnapshot = false
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val input = requireNotNull(context.contentResolver.openInputStream(uri)) {
                "Unable to read document."
            }
            input.use { source ->
                file.outputStream().use { destination ->
                    val buffer = ByteArray(64 * 1024)
                    var bytes = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count == -1) break
                        bytes += count
                        require(bytes <= 64L * 1024 * 1024) { "APK exceeds 64 MiB inspection limit." }
                        digest.update(buffer, 0, count)
                        destination.write(buffer, 0, count)
                    }
                }
            }
            val verification = ApkSignatureInspector.verify(file)
            val signingFlag = if (Build.VERSION.SDK_INT >= 28) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else PackageManager.GET_SIGNATURES
            val flags = PackageManager.GET_CONFIGURATIONS or PackageManager.GET_META_DATA or signingFlag
            val pm = context.packageManager
            val info = requireNotNull(
                if (Build.VERSION.SDK_INT >= 33) {
                    pm.getPackageArchiveInfo(file.path, PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    pm.getPackageArchiveInfo(file.path, flags)
                }
            ) { "Not a readable Android APK." }
            val metadata = info.applicationInfo?.metaData
            val feature = info.reqFeatures?.any { it.name == ExtensionContract.FEATURE } == true
            val declared = metadata?.getInt(ExtensionContract.LIBRARY_VERSION, 0)
                ?.takeIf { it > 0 }
            // A legacy version name is only a metadata hint, not a verified API or identity.
            val fallback = info.versionName?.substringBeforeLast('.')?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it == it.toInt().toDouble() }?.toInt()
            val api = declared ?: fallback
            val signers = if (Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners
            } else info.signatures
            val signerDigests = signers.orEmpty().map {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
                    .joinToString("") { byte -> "%02x".format(byte.toInt() and 255) }
            }.distinct().sorted()
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            ArchiveReport(
                info.packageName, info.versionName ?: "Unknown", code, signerDigests, api,
                ExtensionContract.assess(feature, metadata?.getString(ExtensionContract.SOURCE_CLASS), api),
                digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) },
                verification, file,
            ).also { keepSnapshot = true }
        } finally {
            if (!keepSnapshot) file.delete()
        }
    }
}
