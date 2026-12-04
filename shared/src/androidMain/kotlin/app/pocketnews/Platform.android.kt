package app.pocketnews

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun localOffsetMillis(t: Long): Int = java.util.TimeZone.getDefault().getOffset(t)

actual fun nfd(s: String): String = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)

actual fun systemLocale(): SysLocale = java.util.Locale.getDefault().let { SysLocale(it.language, it.country) }

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

/** HttpURLConnection without automatic redirects (the caller checks every target), gzip, size limit. */
actual fun httpOnce(url: String, timeoutMs: Int, maxBytes: Int, userAgent: String, acceptLanguage: String): RawResponse {
    val c = URL(url).openConnection() as HttpURLConnection
    c.instanceFollowRedirects = false
    c.connectTimeout = timeoutMs
    c.readTimeout = timeoutMs
    c.setRequestProperty("User-Agent", userAgent)
    c.setRequestProperty("Accept-Encoding", "gzip")
    c.setRequestProperty("Accept-Language", acceptLanguage)
    try {
        val code = c.responseCode
        if (code in 300..399) return RawResponse(code, ByteArray(0), null, c.getHeaderField("Location"))
        val raw = (if (code >= 400) c.errorStream else c.inputStream) ?: return RawResponse(code, ByteArray(0), c.contentType)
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
        return RawResponse(code, out.toByteArray(), c.contentType)
    } finally {
        c.disconnect()
    }
}

