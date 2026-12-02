package app.pocketnews.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.pocketnews.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Small image loader: downloads, scales down to [maxPx] and keeps ~16 MB of bitmaps in memory. */
object Images {
    /** Replaceable for UI tests (no network). */
    var download: (String) -> ByteArray? = { url -> runCatching { Http.get(url, 8_000, 3_000_000).takeIf { it.code == 200 }?.body }.getOrNull() }

    private val cache = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    private val failed = HashSet<String>()

    suspend fun load(url: String, maxPx: Int): ImageBitmap? {
        if (!Http.isWebUrl(url)) return null
        val key = "$url@$maxPx"
        cache.get(key)?.let { return it }
        if (synchronized(failed) { key in failed }) return null
        val bmp = withContext(Dispatchers.IO) {
            val bytes = download(url) ?: return@withContext null
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            if (o.outWidth <= 0 || o.outHeight <= 0 || o.outWidth.toLong() * o.outHeight > 100_000_000L) return@withContext null
            var sample = 1
            while (o.outWidth / (sample * 2) >= maxPx && o.outHeight / (sample * 2) >= maxPx / 2) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
        if (bmp == null) synchronized(failed) { failed += key } else cache.put(key, bmp)
        return bmp
    }
}

/** Remote image with a neutral placeholder; [maxPx] = decode size. */
@Composable
fun RemoteImage(url: String?, contentDescription: String?, modifier: Modifier, shape: Shape, maxPx: Int = 300) {
    // a failed image disappears instead of leaving an empty box
    var done by remember(url) { mutableStateOf(false) }
    var img by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        img = url?.let { Images.load(it, maxPx) }
        done = true
    }
    if (done && img == null) return
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        img?.let { Image(it, contentDescription, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
    }
}
