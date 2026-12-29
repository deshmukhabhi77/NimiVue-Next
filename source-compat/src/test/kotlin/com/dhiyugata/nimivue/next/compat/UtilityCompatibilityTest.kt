package com.dhiyugata.nimivue.next.compat

import eu.kanade.tachiyomi.animesource.online.UriType
import eu.kanade.tachiyomi.network.DELETE
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.PUT
import eu.kanade.tachiyomi.util.*
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.jsoup.Jsoup

class UtilityCompatibilityTest {
    @Test fun requestConstructionDoesNotSendAnything() {
        val url = "https://example.org/fixture"
        assertEquals("POST", POST(url).method)
        assertEquals("PUT", PUT(url).method)
        assertEquals("DELETE", DELETE(url).method)
    }

    @Test fun boundedHtmlAndUriTypes() {
        val document = Jsoup.parse("<p class='number'>42</p><p class='label'>Original fixture</p>")
        assertEquals(42, document.selectInt(".number"))
        assertEquals(-1, document.selectInt(".label", -1))
        assertEquals("Original fixture", document.selectText(".label"))
        assertEquals("label", document.selectFirst(".label")!!.attrOrText("class"))
        assertNotEquals(UriType.Anime, UriType.Unknown)
        val response = Response.Builder().request(Request.Builder().url("https://example.org/").build())
            .protocol(Protocol.HTTP_1_1).code(200).message("OK").body("".toResponseBody()).build()
        response.use {
            assertEquals("Hello", it.asJsoup("<h1>Hello</h1>").selectText("h1"))
            try { it.asJsoup("a".repeat(256 * 1024 + 1)); fail("Expected size rejection") }
            catch (_: IllegalArgumentException) {}
        }
        assertTrue(defaultJson.configuration.ignoreUnknownKeys)
    }
}
