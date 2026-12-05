package app.pocketnews

import kotlinx.coroutines.CoroutineDispatcher

/** Small platform layer: everything else in this module is the same code on Android and iOS. */
expect fun nowMillis(): Long

/** Offset of the phone's time zone at [t] (incl. summer time). */
expect fun localOffsetMillis(t: Long): Int

/** Unicode NFD (decomposed) form, used to fold accents. */
expect fun nfd(s: String): String

data class SysLocale(val language: String, val country: String)

expect fun systemLocale(): SysLocale

/** Dispatcher for network and file work. */
expect val ioDispatcher: CoroutineDispatcher

/** One HTTP GET without following redirects to non-web URLs; [location] is set for 3xx answers. */
class RawResponse(val code: Int, val body: ByteArray, val contentType: String?, val location: String? = null)

expect fun httpOnce(url: String, timeoutMs: Int, maxBytes: Int, userAgent: String, acceptLanguage: String): RawResponse

const val APP_VERSION = "2.1.0"
