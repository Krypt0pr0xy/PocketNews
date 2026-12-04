package app.pocketnews

/** Calendar helpers without java.time: civil dates, feed dates (RFC 822 / ISO 8601) and localised day names. */
object Dates {
    private const val DAY = 86_400_000L

    /** Days since 1970-01-01 -> (year, month, day). Algorithm by H. Hinnant. */
    fun civil(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val y = (yoe + era * 400 + if (m <= 2) 1 else 0).toInt()
        return Triple(y, m, d)
    }

    fun epochDay(y: Int, m: Int, d: Int): Long {
        val yy = (if (m <= 2) y - 1 else y).toLong()
        val era = (if (yy >= 0) yy else yy - 399) / 400
        val yoe = yy - era * 400
        val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    private fun floorDiv(a: Long, b: Long) = Math2.floorDiv(a, b)

    fun localEpochDay(t: Long, offset: (Long) -> Int = ::localOffsetMillis): Long = floorDiv(t + offset(t), DAY)

    /** "2026-12-03" in the phone's time zone. */
    fun isoDay(t: Long, offset: (Long) -> Int = ::localOffsetMillis): String = isoOf(localEpochDay(t, offset))

    fun isoOf(epochDay: Long): String = civil(epochDay).let { (y, m, d) -> "$y-${Fmt.two(m)}-${Fmt.two(d)}" }

    fun parseIsoDay(s: String): Long? {
        val p = s.split('-')
        if (p.size != 3) return null
        val y = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        val d = p[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null
        return epochDay(y, m, d)
    }

    /** Local "HH:mm". */
    fun hm(t: Long, offset: (Long) -> Int = ::localOffsetMillis): String {
        val ms = Math2.floorMod(t + offset(t), DAY)
        return Fmt.two((ms / 3_600_000).toInt()) + ":" + Fmt.two(((ms / 60_000) % 60).toInt())
    }

    /** Local hour 0..23. */
    fun hour(t: Long, offset: (Long) -> Int = ::localOffsetMillis): Int = (Math2.floorMod(t + offset(t), DAY) / 3_600_000).toInt()

    private val WEEKDAYS = mapOf(
        "de" to listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"),
        "en" to listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
        "fr" to listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"),
        "it" to listOf("lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato", "domenica"),
    )
    private val MONTHS = mapOf(
        "de" to listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"),
        "en" to listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"),
        "fr" to listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"),
        "it" to listOf("gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"),
    )

    /** "Mittwoch, 2. Dezember" / "Wednesday 2 December" / "Mercredi 2 décembre" / "Mercoledì 2 dicembre" */
    fun dayName(epochDay: Long, lang: String): String {
        val l = if (lang in WEEKDAYS) lang else "de"
        val wd = WEEKDAYS.getValue(l)[Math2.floorMod(epochDay + 3, 7L).toInt()]   // 1970-01-01 was a Thursday
        val (_, m, d) = civil(epochDay)
        val mn = MONTHS.getValue(l)[m - 1]
        val s = if (l == "de") "$wd, $d. $mn" else "$wd $d $mn"
        return s.replaceFirstChar { it.uppercase() }
    }

    // ---- feed dates ----

    private val ISO = Regex("""^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::(\d{2})(?:[.,]\d+)?)?\s*(Z|[+-]\d{2}:?\d{2})$""", RegexOption.IGNORE_CASE)
    private val RFC = Regex("""^(?:[A-Za-z]{3,9},?\s+)?(\d{1,2})\s+([A-Za-z]{3,9})\.?\s+(\d{2,4})\s+(\d{1,2}):(\d{2})(?::(\d{2}))?\s*([A-Za-z]{1,5}|[+-]\d{4}|[+-]\d{2}:\d{2})?$""")
    private val MON = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val ZONES = mapOf(
        "gmt" to 0, "ut" to 0, "utc" to 0, "z" to 0, "est" to -300, "edt" to -240, "cst" to -360, "cdt" to -300,
        "mst" to -420, "mdt" to -360, "pst" to -480, "pdt" to -420, "cet" to 60, "cest" to 120, "mez" to 60, "mesz" to 120,
        "bst" to 60, "eet" to 120, "eest" to 180, "wet" to 0, "west" to 60,
    )

    private fun offsetMinutes(z: String?): Int? {
        if (z.isNullOrEmpty()) return 0
        if (z[0] == '+' || z[0] == '-') {
            val digits = z.substring(1).replace(":", "")
            if (digits.length != 4) return null
            val v = digits.substring(0, 2).toInt() * 60 + digits.substring(2).toInt()
            return if (z[0] == '-') -v else v
        }
        return ZONES[z.lowercase()]
    }

    private fun epoch(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int, offMin: Int): Long? {
        if (mo !in 1..12 || d !in 1..31 || h !in 0..23 || mi !in 0..59 || s !in 0..60) return null
        return (epochDay(y, mo, d) * 86_400L + h * 3600L + mi * 60L + s - offMin * 60L) * 1000L
    }

    /** RSS (RFC 822/1123) or Atom (ISO 8601 with offset) date in epoch ms, or null. */
    fun parseFeedDate(s: String): Long? {
        val t = s.trim()
        ISO.find(t)?.let { m ->
            val g = m.groupValues
            val off = offsetMinutes(g[7].uppercase().let { if (it == "Z") "z" else it }) ?: return null
            return epoch(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].toInt(), g[5].toInt(), g[6].ifEmpty { "0" }.toInt(), off)
        }
        RFC.find(t)?.let { m ->
            val g = m.groupValues
            val mo = MON.indexOf(g[2].take(3).lowercase()) + 1
            if (mo == 0) return null
            var y = g[3].toInt()
            if (g[3].length == 2) y += if (y < 50) 2000 else 1900
            val off = offsetMinutes(g[7]) ?: return null
            return epoch(y, mo, g[1].toInt(), g[4].toInt(), g[5].toInt(), g[6].ifEmpty { "0" }.toInt(), off)
        }
        return null
    }
}

internal object Math2 {
    fun floorDiv(a: Long, b: Long): Long { val q = a / b; return if ((a % b != 0L) && ((a xor b) < 0)) q - 1 else q }
    fun floorMod(a: Long, b: Long): Long = a - floorDiv(a, b) * b
}
