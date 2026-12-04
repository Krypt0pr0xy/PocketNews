package app.pocketnews.net

import app.pocketnews.Fmt
import app.pocketnews.httpOnce

/** Minimal HTTP GET (platform transport, follows redirects incl. http->https, gzip, size limit). */
object Http {
    const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36 PocketNews/1.4"

    class Response(val code: Int, val body: ByteArray, val contentType: String?) {
        fun text(): String = decode(body, contentType)
    }

    /** Only web links: feeds are untrusted and must not make the app open file:, content:, intent: or javascript: URLs. */
    fun isWebUrl(url: String?): Boolean =
        url != null && url.length < 2048 && (url.startsWith("https://", true) || url.startsWith("http://", true)) && url.none { it.isWhitespace() }

    /** Plain app name: some sites block browser-like user agents of apps (Guardian, Yahoo). */
    const val APP_UA = "PocketNews/1.4"

    private const val ACCEPT_LANGUAGE = "de-CH,de;q=0.9,en;q=0.5"

    /** GET; on 403/429 with the browser-like agent it tries once more with [APP_UA]. */
    fun get(url: String, timeoutMs: Int = 12_000, maxBytes: Int = 4_000_000, userAgent: String = UA): Response {
        val r = getOnce(url, timeoutMs, maxBytes, userAgent)
        return if ((r.code == 403 || r.code == 429) && userAgent != APP_UA) getOnce(url, timeoutMs, maxBytes, APP_UA) else r
    }

    private fun getOnce(url: String, timeoutMs: Int, maxBytes: Int, userAgent: String): Response {
        var u = url
        repeat(5) {
            require(isWebUrl(u)) { "not a web URL" }
            val r = httpOnce(u, timeoutMs, maxBytes, userAgent, ACCEPT_LANGUAGE)
            if (r.code in 300..399) {
                val loc = r.location ?: return Response(r.code, ByteArray(0), null)
                u = Fmt.resolve(u, loc)
                return@repeat
            }
            return Response(r.code, r.body, r.contentType)
        }
        throw okio.IOException("too many redirects: $url")
    }

    private val XML_ENC = Regex("""<\?xml[^>]*encoding=["']([\w\-]+)["']""")
    private val META_ENC = Regex("""<meta[^>]*charset=["']?([\w\-]+)""", RegexOption.IGNORE_CASE)

    /** Charset from the Content-Type header, the XML prolog or a meta tag; default UTF-8. */
    fun decode(body: ByteArray, contentType: String?): String {
        val head = latin1(body, minOf(body.size, 2048))
        val name = contentType?.substringAfter("charset=", "")?.trim()?.trim('"')?.takeIf { it.isNotEmpty() }
            ?: XML_ENC.find(head)?.groupValues?.get(1)
            ?: META_ENC.find(head)?.groupValues?.get(1)
        val text = when (name?.lowercase()?.replace("_", "-")) {
            "iso-8859-1", "latin1", "latin-1", "iso8859-1", "us-ascii", "ascii" -> latin1(body, body.size)
            "windows-1252", "cp1252" -> cp1252(body)
            else -> body.decodeToString()
        }
        return text.removePrefix("﻿")
    }

    private fun latin1(b: ByteArray, n: Int): String {
        val c = CharArray(n) { (b[it].toInt() and 0xff).toChar() }
        return c.concatToString()
    }

    private const val CP1252 = "€�‚ƒ„…†‡ˆ‰Š‹Œ�Ž��‘’“”•–—˜™š›œ�žŸ"

    private fun cp1252(b: ByteArray): String {
        val c = CharArray(b.size) {
            val v = b[it].toInt() and 0xff
            if (v in 0x80..0x9f) CP1252[v - 0x80] else v.toChar()
        }
        return c.concatToString()
    }
}
