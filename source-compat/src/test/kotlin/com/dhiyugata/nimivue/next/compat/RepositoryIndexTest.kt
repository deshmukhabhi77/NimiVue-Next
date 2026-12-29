@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.network.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.encodeToByteArray
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class RepositoryIndexTest {
    private val pin = "a".repeat(64)
    private val base = "https://example.org/repo/"
    private val item = StoreEntry("Fixture source", "org.example.fixture", StoreResources("fixture.apk", "fixture.png"),
        "17", 1, "17.1", Warning.SAFE)
    private val store = Store("Fixture repo", signingKey = pin, extensionList = StoreList(listOf(item)))

    @Test fun protobufMetadata() = runBlocking {
        val result = RepositoryIndex(MetadataTransport { ProtoBuf.encodeToByteArray(store) })
            .preview(base + "index.pb", pin)
        assertEquals("Fixture repo", result.name)
        assertEquals("org.example.fixture", result.entries.single().packageName)
    }
    @Test fun legacyMetadata() = runBlocking {
        val transport = MetadataTransport { url ->
            when (url.encodedPath) {
                "/repo/repo.json" -> """{"meta":{"name":"Fixture","signingKeyFingerprint":"$pin"}}""".toByteArray()
                "/repo/index.min.json" -> """[{"name":"Fixture","pkg":"org.example.fixture","code":1,"version":"17.1","nsfw":0}]""".toByteArray()
                else -> error("Unanticipated request")
            }
        }
        assertEquals(1, RepositoryIndex(transport).preview(base + "index.min.json", pin).entries.size)
    }
    @Test fun mismatchedPinStopsBeforeList() = runBlocking {
        var calls = 0
        val index = RepositoryIndex(MetadataTransport {
            calls++
            """{"meta":{"name":"Fixture","signingKeyFingerprint":"$pin"}}""".toByteArray()
        })
        try { index.preview(base + "repo.json", "b".repeat(64)); fail("Expected fingerprint rejection") }
        catch (_: IllegalArgumentException) {}
        assertEquals(1, calls)
    }
    @Test fun crossOriginIndexRejected() = runBlocking {
        var calls = 0
        val index = RepositoryIndex(MetadataTransport {
            calls++
            """{"index_v2":"https://other.example.org/index.pb","meta":{"name":"Fixture","signingKeyFingerprint":"$pin"}}""".toByteArray()
        })
        try { index.preview(base + "repo.json", pin); fail("Expected origin rejection") }
        catch (_: IllegalArgumentException) {}
        assertEquals(1, calls)
    }
    @Test fun rejectUnsafeUrlAndAddresses() {
        listOf("http://example.org/a", "https://user:pass@example.org/a", "https://127.0.0.1/a",
            "https://example.org/a#fragment", "https://example.org:8443/a").forEach { bad ->
            try { RepositoryUrlPolicy.parse(bad); fail("Allowed $bad") } catch (_: IllegalArgumentException) {}
        }
        listOf("127.0.0.1", "10.0.0.1", "192.168.1.2", "169.254.169.254", "100.64.0.1", "::1").forEach {
            assertFalse(RepositoryUrlPolicy.publicAddress(InetAddress.getByName(it)))
        }
        assertTrue(RepositoryUrlPolicy.publicAddress(InetAddress.getByName("8.8.8.8")))
    }
    @Test fun gzipDecodingBound() {
        val stream = ByteArrayOutputStream()
        GZIPOutputStream(stream).use { it.write("metadata".toByteArray()) }
        assertEquals("metadata", RepositoryTransport.unpack(stream.toByteArray()).toString(Charsets.UTF_8))
        val large = ByteArrayOutputStream()
        GZIPOutputStream(large).use { it.write(ByteArray(RepositoryTransport.MAX_BYTES + 1)) }
        try { RepositoryTransport.unpack(large.toByteArray()); fail("Expected size rejection") }
        catch (_: java.io.IOException) {}
    }
}
