package app.pocketnews

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** Number formatting without java.util (same result on Android and iOS). */
object Fmt {
    /** Fixed decimals, rounded half up; [comma] = decimal comma (de/fr/it). */
    fun fixed(v: Double, decimals: Int, comma: Boolean, plus: Boolean = false, group: String = ""): String {
        val f = 10.0.pow(decimals)
        val scaled = floor(abs(v) * f + 0.5).toLong()
        val p = 10.0.pow(decimals).toLong()
        var int = (scaled / p).toString()
        if (group.isNotEmpty()) int = int.reversed().chunked(3).joinToString(group).reversed()
        val frac = if (decimals > 0) (if (comma) "," else ".") + (scaled % p).toString().padStart(decimals, '0') else ""
        val sign = when {
            v < 0 && scaled != 0L -> "-"
            plus -> "+"
            else -> ""
        }
        return sign + int + frac
    }

    fun two(n: Int) = n.toString().padStart(2, '0')
    fun hex(n: Int) = n.toUInt().toString(16)

    /** Like URLEncoder.encode (UTF-8, form encoding). */
    fun urlEncode(s: String): String = buildString {
        for (b in s.encodeToByteArray()) {
            val c = (b.toInt() and 0xff).toChar()
            when {
                c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in ".-*_" -> append(c)
                c == ' ' -> append('+')
                else -> append('%').append("0123456789ABCDEF"[(b.toInt() shr 4) and 0xf]).append("0123456789ABCDEF"[b.toInt() and 0xf])
            }
        }
    }

    /** Path of an http(s) URL (like java.net.URI.path, without decoding). */
    fun urlPath(url: String): String {
        val rest = url.substringAfter("://", "")
        val slash = rest.indexOf('/')
        if (slash < 0) return ""
        return rest.substring(slash).substringBefore('?').substringBefore('#')
    }

    /** Resolves a redirect target against [base]. */
    fun resolve(base: String, loc: String): String {
        val l = loc.trim()
        if (l.startsWith("http://", true) || l.startsWith("https://", true)) return l
        val scheme = base.substringBefore("://")
        val host = base.substringAfter("://").substringBefore('/').substringBefore('?')
        return when {
            l.startsWith("//") -> "$scheme:$l"
            l.startsWith("/") -> "$scheme://$host$l"
            else -> base.substringBefore('?').substringBeforeLast('/') + "/" + l
        }
    }
}
