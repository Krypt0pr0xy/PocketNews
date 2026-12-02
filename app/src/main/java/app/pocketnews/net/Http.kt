package app.pocketnews.net

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream

/** Minimal HTTP GET (HttpURLConnection, follows redirects incl. http->https, gzip, size limit). */
object Http {
    const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36 PocketNews/1.3"

    class Response(val code: Int, val body: ByteArray, val contentType: String?) {
        fun text(): String = decode(body, contentType)
    }

    /** Only web links: feeds are untrusted and must not make the app open file:, content:, intent: or javascript: URLs. */
    fun isWebUrl(url: String?): Boolean =
        url != null && url.length < 2048 && (url.startsWith("https://", true) || url.startsWith("http://", true)) && url.none { it.isWhitespace() }

    /** Plain app name: some sites block browser-like user agents of apps (Guardian, Yahoo). */
    const val APP_UA = "PocketNews/1.3 (Android)"

    /** GET; on 403/429 with the browser-like agent it tries once more with [APP_UA]. */
    fun get(url: String, timeoutMs: Int = 12_000, maxBytes: Int = 4_000_000, userAgent: String = UA): Response {
        val r = getOnce(url, timeoutMs, maxBytes, userAgent)
        return if ((r.code == 403 || r.code == 429) && userAgent != APP_UA) getOnce(url, timeoutMs, maxBytes, APP_UA) else r
    }

    private fun getOnce(url: String, timeoutMs: Int, maxBytes: Int, userAgent: String): Response {
        var u = url
        repeat(5) {
            require(isWebUrl(u)) { "not a web URL" }
            val c = URL(u).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.setRequestProperty("User-Agent", userAgent)
            c.setRequestProperty("Accept-Encoding", "gzip")
            c.setRequestProperty("Accept-Language", "de-CH,de;q=0.9,en;q=0.5")
            try {
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location") ?: return Response(code, ByteArray(0), null)
                    u = URL(URL(u), loc).toString()
                    return@repeat
                }
                val raw = (if (code >= 400) c.errorStream else c.inputStream) ?: return Response(code, ByteArray(0), c.contentType)
                val input = if ("gzip".equals(c.contentEncoding, true)) GZIPInputStream(raw) else raw
                val out = ByteArrayOutputStream()
                input.use {
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = it.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > maxBytes) break
                    }
                }
                return Response(code, out.toByteArray(), c.contentType)
            } finally {
                c.disconnect()
            }
        }
        throw java.io.IOException("too many redirects: $url")
    }

    private val XML_ENC = Regex("""<\?xml[^>]*encoding=["']([\w\-]+)["']""")
    private val META_ENC = Regex("""<meta[^>]*charset=["']?([\w\-]+)""", RegexOption.IGNORE_CASE)

    /** Charset from the Content-Type header, the XML prolog or a meta tag; default UTF-8. */
    fun decode(body: ByteArray, contentType: String?): String {
        val head = String(body, 0, minOf(body.size, 2048), Charsets.ISO_8859_1)
        val name = contentType?.substringAfter("charset=", "")?.trim()?.trim('"')?.takeIf { it.isNotEmpty() }
            ?: XML_ENC.find(head)?.groupValues?.get(1)
            ?: META_ENC.find(head)?.groupValues?.get(1)
        val cs = runCatching { Charset.forName(name ?: "UTF-8") }.getOrDefault(Charsets.UTF_8)
        return String(body, cs).removePrefix("\uFEFF")
    }
}
