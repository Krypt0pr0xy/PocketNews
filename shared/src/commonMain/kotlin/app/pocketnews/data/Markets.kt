package app.pocketnews.data

import app.pocketnews.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import app.pocketnews.tr
import app.pocketnews.json.JSONObject
import kotlin.math.abs

data class Instrument(val symbol: String, val name: String, val index: Boolean = false)

/** Last price and change against the previous close. */
data class Quote(
    val symbol: String,
    val name: String,
    val price: Double,
    val changePct: Double,
    val currency: String,
    val closes: List<Double>,   // last trading days, oldest first (sparkline)
    val time: Long,
)

/**
 * Stock market overview: indices, currencies, gold, oil, bitcoin and the user's own shares.
 * Data: Yahoo Finance chart endpoint (public, no key, unofficial; may change). Pure parsing logic is testable.
 */
object Markets {
    private val SMI = Instrument("^SSMI", "SMI", true)
    private val DAX = Instrument("^GDAXI", "DAX", true)
    private val ATX = Instrument("^ATX", "ATX", true)
    private val CAC = Instrument("^FCHI", "CAC 40", true)
    private val MIB = Instrument("FTSEMIB.MI", "FTSE MIB", true)
    private val FTSE = Instrument("^FTSE", "FTSE 100", true)
    private val STOXX = Instrument("^STOXX50E", "Euro Stoxx 50", true)
    private val SPX = Instrument("^GSPC", "S&P 500", true)
    private val DOW = Instrument("^DJI", "Dow Jones", true)
    private val NDQ = Instrument("^IXIC", "Nasdaq", true)
    private val COMMON = listOf(Instrument("GC=F", "Gold"), Instrument("BZ=F", "Öl (Brent)"), Instrument("BTC-USD", "Bitcoin"))

    /** Home index first, then the big markets, the home currency, gold, oil and bitcoin. */
    fun forCountry(c: Country): List<Instrument> = when (c) {
        Country.CH -> listOf(SMI, DAX, SPX, NDQ, Instrument("EURCHF=X", "EUR/CHF"), Instrument("CHF=X", "USD/CHF"))
        Country.DE -> listOf(DAX, STOXX, SPX, NDQ, Instrument("EURUSD=X", "EUR/USD"))
        Country.AT -> listOf(ATX, DAX, SPX, NDQ, Instrument("EURUSD=X", "EUR/USD"))
        Country.FR -> listOf(CAC, STOXX, SPX, NDQ, Instrument("EURUSD=X", "EUR/USD"))
        Country.IT -> listOf(MIB, STOXX, SPX, NDQ, Instrument("EURUSD=X", "EUR/USD"))
        Country.UK -> listOf(FTSE, DAX, SPX, NDQ, Instrument("GBPUSD=X", "GBP/USD"), Instrument("EURGBP=X", "EUR/GBP"))
        Country.US, Country.INT -> listOf(SPX, DOW, NDQ, DAX, Instrument("EURUSD=X", "EUR/USD"))
    } + COMMON

    /** The 1.1 list (Switzerland). */
    val defaults: List<Instrument> get() = forCountry(Country.CH)
    private val allIndices = listOf(SMI, DAX, ATX, CAC, MIB, FTSE, STOXX, SPX, DOW, NDQ).map { it.symbol }.toSet()

    fun url(symbol: String) =
        "https://query1.finance.yahoo.com/v8/finance/chart/" + app.pocketnews.Fmt.urlEncode(symbol) + "?range=5d&interval=1d"

    /** One request for all symbols (Yahoo throttles many single requests). */
    fun sparkUrl(symbols: List<String>) =
        "https://query1.finance.yahoo.com/v7/finance/spark?symbols=" + symbols.joinToString(",") { app.pocketnews.Fmt.urlEncode(it) } + "&range=5d&interval=1d"

    /** Yahoo blocks browser-like user agents of apps; a plain app name is accepted. */
    const val MARKET_UA = Http.APP_UA

    fun parseSpark(json: String, list: List<Instrument>): List<Quote> = runCatching {
        val res = JSONObject(json).getJSONObject("spark").getJSONArray("result")
        val bySymbol = list.associateBy { it.symbol }
        (0 until res.length()).mapNotNull { i ->
            val o = res.getJSONObject(i)
            val inst = bySymbol[o.getString("symbol")] ?: return@mapNotNull null
            parseResult(o.getJSONArray("response").getJSONObject(0), inst)
        }.sortedBy { q -> list.indexOfFirst { it.symbol == q.symbol } }
    }.getOrElse { emptyList() }

    /** Parses one chart response; change = last close vs. the close of the trading day before. */
    fun parse(json: String, inst: Instrument): Quote? = runCatching {
        parseResult(JSONObject(json).getJSONObject("chart").getJSONArray("result").getJSONObject(0), inst)
    }.getOrNull()

    private fun parseResult(r: JSONObject, inst: Instrument): Quote? = runCatching {
        val meta = r.getJSONObject("meta")
        val arr = r.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0).getJSONArray("close")
        val closes = (0 until arr.length()).mapNotNull { i -> arr.opt(i).let { if (it is Number) it.toDouble() else null } }
        val price = meta.optDouble("regularMarketPrice").takeIf { !it.isNaN() } ?: closes.last()
        val prev = when {
            closes.size >= 2 && abs(closes.last() - price) / price < 1e-6 -> closes[closes.size - 2]
            closes.isNotEmpty() && abs(closes.last() - price) / price >= 1e-6 -> closes.last()   // trading day not closed yet
            else -> return null
        }
        val name = inst.name.ifBlank { meta.optString("shortName").trim().ifBlank { inst.symbol } }
        Quote(inst.symbol, name, price, (price - prev) / prev * 100.0, meta.optString("currency"), closes, meta.optLong("regularMarketTime") * 1000)
    }.getOrNull()

    /** All quotes in one spark request; symbols missing there are fetched one by one (max. 4 at a time). */
    suspend fun fetch(list: List<Instrument>, http: (String) -> Http.Response = { Http.get(it, 8_000, 1_000_000, MARKET_UA) }): List<Quote> =
        withContext(app.pocketnews.ioDispatcher) {
            val spark = runCatching { http(sparkUrl(list.map { it.symbol })).takeIf { it.code == 200 }?.let { parseSpark(it.text(), list) } }.getOrNull().orEmpty()
            val missing = list.filter { i -> spark.none { it.symbol == i.symbol } }
            val single = coroutineScope {
                missing.chunked(4).flatMap { chunk ->
                    chunk.map { inst -> async { runCatching { http(url(inst.symbol)).takeIf { it.code == 200 }?.let { parse(it.text(), inst) } }.getOrNull() } }
                        .awaitAll().filterNotNull()
                }
            }
            (spark + single).sortedBy { q -> list.indexOfFirst { it.symbol == q.symbol } }
        }

    /** Own shares from the settings text ("NESN.SW, UBSG.SW"). */
    fun watchlist(text: String): List<Instrument> =
        text.split(',', ';', ' ', '\n').map { it.trim().uppercase() }.filter { SYMBOL.matches(it) }.distinct().take(12).map { Instrument(it, "") }

    private val SYMBOL = Regex("[A-Z0-9^.=\\-]{1,15}")

    /** Number format of the app language (de/fr/it: comma decimals; Swiss thousands with '). */
    private fun comma() = app.pocketnews.I18n.lang != "en"
    fun pct(v: Double): String = app.pocketnews.Fmt.fixed(v, 1, comma(), plus = true) + " %"
    fun price(q: Quote): String = when {
        q.price >= 1000 -> app.pocketnews.Fmt.fixed(q.price, 0, false, group = if (app.pocketnews.I18n.lang == "en") "," else "'")
        q.price >= 10 -> app.pocketnews.Fmt.fixed(q.price, 2, comma())
        else -> app.pocketnews.Fmt.fixed(q.price, 4, comma())
    }

    /**
     * The main currency pair for a country and how to read it: (symbol, currency key, true = a rising pair
     * means the home currency gets weaker).
     */
    private fun homePair(c: Country): Triple<String, String, Boolean> = when (c) {
        Country.CH -> Triple("EURCHF=X", "Der Franken", true)          // EUR/CHF up: franc weaker
        Country.UK -> Triple("GBPUSD=X", "Das Pfund", false)           // GBP/USD up: pound stronger
        Country.US, Country.INT -> Triple("EURUSD=X", "Der Dollar", true)
        else -> Triple("EURUSD=X", "Der Euro", false)
    }

    private fun versus(c: Country) = when (c) {
        Country.CH, Country.US, Country.INT -> tr("zum Euro")
        else -> tr("zum Dollar")
    }

    /** One or two sentences in the app language: market mood, index moves, the home currency, the biggest mover. */
    fun summary(quotes: List<Quote>, home: Country = Country.CH): String {
        if (quotes.isEmpty()) return ""
        val by = quotes.associateBy { it.symbol }
        val indices = quotes.filter { it.symbol in allIndices }
        val sb = StringBuilder()
        if (indices.isNotEmpty()) {
            val avg = indices.map { it.changePct }.average()
            val mood = when {
                avg >= 1.5 -> tr("Kräftige Gewinne an den Börsen")
                avg >= 0.4 -> tr("Freundliche Börsen")
                avg > -0.4 -> tr("Börsen kaum verändert")
                avg > -1.5 -> tr("Leichte Verluste an den Börsen")
                else -> tr("Deutliche Verluste an den Börsen")
            }
            sb.append(mood).append(if (app.pocketnews.I18n.lang == "fr") " : " else ": ").append(indices.joinToString(", ") { "${it.name} ${pct(it.changePct)}" }).append('.')
        }
        val (sym, cur, risingIsWeaker) = homePair(home)
        by[sym]?.let { q ->
            val weaker = if (risingIsWeaker) q.changePct > 0.3 else q.changePct < -0.3
            val stronger = if (risingIsWeaker) q.changePct < -0.3 else q.changePct > 0.3
            val verb = when {
                weaker -> tr("{0} schwächt sich {1} ab", tr(cur), versus(home))
                stronger -> tr("{0} legt {1} zu", tr(cur), versus(home))
                else -> tr("{0} bleibt {1} stabil", tr(cur), versus(home))
            }
            sb.append(' ').append(verb).append(" (").append(q.name).append(' ').append(price(q)).append(").")
        }
        val others = quotes.filter { q -> q.symbol !in allIndices && !q.symbol.endsWith("=X") }
        others.maxByOrNull { abs(it.changePct) }?.takeIf { abs(it.changePct) >= 2.0 }?.let {
            val name = tr(it.name)
            sb.append(' ').append(if (it.changePct > 0) tr("{0} steigt {1}", name, pct(abs(it.changePct)).removePrefix("+")) else tr("{0} fällt {1}", name, pct(abs(it.changePct)).removePrefix("+"))).append('.')
        }
        return sb.toString().trim()
    }
}
