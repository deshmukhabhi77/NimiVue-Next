@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package com.dhiyugata.nimivue.next.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import okhttp3.HttpUrl
import java.util.Locale

data class RepositoryEntry(val name: String, val packageName: String, val versionCode: Long,
    val versionName: String, val artifactSha256: String?, val warning: String)
data class RepositoryPreview(val url: String, val name: String, val claimedFingerprint: String,
    val entries: List<RepositoryEntry>)

@Serializable
internal data class LegacyRepo(@SerialName("index_v2") val indexV2: String? = null, val meta: LegacyMeta)
@Serializable
internal data class LegacyMeta(val name: String, val signingKeyFingerprint: String)
@Serializable
internal data class LegacyEntry(val name: String, val pkg: String, val code: Long, val version: String,
    val nsfw: Int = 0, val sha256: String? = null)

@Serializable
internal data class Store(
    @ProtoNumber(1) val name: String,
    @ProtoNumber(2) val badgeLabel: String = "",
    @ProtoNumber(3) val signingKey: String,
    @ProtoNumber(4) val contact: Contact? = null,
    @ProtoNumber(101) val extensionList: StoreList? = null,
    @ProtoNumber(102) val extensionListUrl: String? = null,
)
@Serializable
internal data class Contact(@ProtoNumber(1) val website: String, @ProtoNumber(2) val discord: String? = null)
@Serializable
internal data class StoreList(@ProtoNumber(1) val extensions: List<StoreEntry>)
@Serializable
internal data class StoreEntry(
    @ProtoNumber(1) val name: String,
    @ProtoNumber(2) val packageName: String,
    @ProtoNumber(3) val resources: StoreResources,
    @ProtoNumber(4) val extensionLib: String,
    @ProtoNumber(5) val versionCode: Long,
    @ProtoNumber(6) val versionName: String,
    @ProtoNumber(7) val contentWarning: Warning = Warning.UNSPECIFIED,
    @ProtoNumber(8) val isTorrent: Boolean = false,
    @ProtoNumber(9) val sources: List<StoreSource> = emptyList(),
)
@Serializable
internal data class StoreResources(@ProtoNumber(1) val apkUrl: String, @ProtoNumber(2) val iconUrl: String,
    @ProtoNumber(3) val sha256: String? = null)
@Serializable
internal data class StoreSource(@ProtoNumber(1) val id: Long, @ProtoNumber(2) val name: String,
    @ProtoNumber(3) val language: String, @ProtoNumber(4) val homeUrl: String = "",
    @ProtoNumber(5) val mirrorUrls: List<String> = emptyList(), @ProtoNumber(6) val message: String? = null)
@Serializable
internal enum class Warning {
    @ProtoNumber(0) @JsonNames("CONTENT_WARNING_UNSPECIFIED") UNSPECIFIED,
    @ProtoNumber(1) @JsonNames("CONTENT_WARNING_SAFE") SAFE,
    @ProtoNumber(2) @JsonNames("CONTENT_WARNING_MIXED") MIXED,
    @ProtoNumber(3) @JsonNames("CONTENT_WARNING_NSFW") NSFW,
}

/** Metadata only. A claimed signer fingerprint is neither verified APK evidence nor an execution grant. */
class RepositoryIndex(private val transport: MetadataTransport = RepositoryTransport()) {
    private val json = Json { ignoreUnknownKeys = true }
    private val hex = Regex("[0-9a-f]{64}")
    private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    fun fingerprint(value: String): String = value.trim().replace(":", "").lowercase(Locale.ROOT)
        .also { require(hex.matches(it)) { "Expected a SHA-256 fingerprint" } }

    private fun checkedEntry(name: String, pkg: String, code: Long, version: String, sha: String?,
                             warning: String): RepositoryEntry {
        require(name.isNotBlank() && name.length <= 200 && packagePattern.matches(pkg) &&
            pkg.length <= 250 && code > 0 && version.isNotBlank() && version.length <= 80)
        val digest = sha?.let { fingerprint(it) }
        return RepositoryEntry(name, pkg, code, version, digest, warning)
    }

    private fun sameOriginUrl(base: HttpUrl, value: String): HttpUrl {
        val resolved = requireNotNull(base.resolve(value)) { "Invalid nested index URL" }
        val checked = RepositoryUrlPolicy.parse(resolved.toString())
        require(RepositoryUrlPolicy.sameOrigin(base, checked)) { "Cross-origin index needs separate review" }
        return checked
    }

    private suspend fun request(url: HttpUrl): ByteArray {
        val content = transport.fetch(url)
        require(content.size <= RepositoryTransport.MAX_BYTES) { "Index exceeds size limit" }
        return content
    }

    private fun isJsonObject(bytes: ByteArray): Boolean =
        bytes.firstOrNull { it.toInt().toChar() !in " \r\n\t" } == '{'.code.toByte()

    suspend fun preview(value: String, expected: String): RepositoryPreview {
        var url = RepositoryUrlPolicy.parse(value)
        val pin = fingerprint(expected)
        if (url.encodedPath.endsWith("/index.min.json")) {
            url = sameOriginUrl(url, "repo.json")
        }
        var bytes = request(url)
        if (isJsonObject(bytes)) {
            val document = json.parseToJsonElement(bytes.toString(Charsets.UTF_8))
            val legacy = runCatching { json.decodeFromString<LegacyRepo>(document.toString()) }.getOrNull()
            if (legacy != null) {
                require(fingerprint(legacy.meta.signingKeyFingerprint) == pin) { "Repository fingerprint differs" }
                val newIndex = legacy.indexV2
                if (newIndex == null) {
                    val listUrl = sameOriginUrl(url, "index.min.json")
                    val list = json.decodeFromString<List<LegacyEntry>>(request(listUrl).toString(Charsets.UTF_8))
                    require(list.size <= 3000)
                    return result(url, legacy.meta.name, pin, list.map {
                        checkedEntry(it.name, it.pkg, it.code, it.version, it.sha256, if (it.nsfw == 0) "Unspecified" else "Restricted")
                    })
                }
                url = sameOriginUrl(url, newIndex)
                bytes = request(url)
            }
        }
        val store = if (isJsonObject(bytes)) json.decodeFromString<Store>(bytes.toString(Charsets.UTF_8))
            else ProtoBuf.decodeFromByteArray<Store>(bytes)
        require(fingerprint(store.signingKey) == pin) { "Repository fingerprint differs" }
        val list = store.extensionList ?: store.extensionListUrl?.let { nested ->
            val next = request(sameOriginUrl(url, nested))
            if (isJsonObject(next)) json.decodeFromString<StoreList>(next.toString(Charsets.UTF_8))
            else ProtoBuf.decodeFromByteArray<StoreList>(next)
        } ?: throw IllegalArgumentException("Repository does not contain an extension list")
        require(list.extensions.size <= 3000)
        return result(url, store.name, pin, list.extensions.map {
            checkedEntry(it.name, it.packageName, it.versionCode, it.versionName, it.resources.sha256, it.contentWarning.name)
        })
    }
    private fun result(url: HttpUrl, name: String, pin: String, entries: List<RepositoryEntry>): RepositoryPreview {
        require(name.isNotBlank() && name.length <= 120)
        require(entries.map { it.packageName }.distinct().size == entries.size) { "Duplicate package names" }
        return RepositoryPreview(url.toString(), name, pin, entries)
    }
}
