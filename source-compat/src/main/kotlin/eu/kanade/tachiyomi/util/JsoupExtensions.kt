package eu.kanade.tachiyomi.util

import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.ByteArrayOutputStream

/** Pure HTML helpers; no scripts, URL fetching, or source dispatch. */
fun Element.selectText(css: String, defaultValue: String? = null): String? =
    selectFirst(css)?.text() ?: defaultValue

fun Element.selectInt(css: String, defaultValue: Int = 0): Int =
    selectFirst(css)?.text()?.toIntOrNull() ?: defaultValue

fun Element.attrOrText(css: String): String = if (css == "text") text() else attr(css)

/** Parse only a response already provided by the caller, using a bounded buffer. */
fun Response.asJsoup(html: String? = null): Document {
    val max = 256 * 1024
    val text = if (html != null) {
        require(html.toByteArray(Charsets.UTF_8).size <= max) { "HTML exceeds size limit" }
        html
    } else {
        val responseBody = requireNotNull(body)
        require(responseBody.contentLength() <= max) { "HTML exceeds size limit" }
        val bytes = responseBody.byteStream().use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= max) { "HTML exceeds size limit" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        bytes.toString(responseBody.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8)
    }
    return Jsoup.parse(text, request.url.toString())
}
