package com.islandos.app.extras

import android.graphics.Bitmap
import android.graphics.Color
import androidx.collection.LruCache
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts a vivid, high-contrast accent color from album artwork using the AndroidX
 * [Palette] API on a background dispatcher, with a small LRU cache.
 */
object AlbumArtPalette {

    private val cache = LruCache<Int, Int>(24)

    suspend fun extractAccentArgb(bitmap: Bitmap?): Int? {
        if (bitmap == null || bitmap.isRecycled) return null
        val key = bitmap.generationId
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.Default) {
            runCatching {
                val palette = Palette.from(bitmap).maximumColorCount(12).generate()
                val raw = palette.getVibrantColor(
                    palette.getLightVibrantColor(
                        palette.getDominantColor(0xFFFF375F.toInt())
                    )
                )
                val tuned = ensureReadableOnOled(raw)
                cache.put(key, tuned)
                tuned
            }.getOrNull()
        }
    }

    /**
     * Lifts overly dark swatches so text and equalizer bars remain crisp on `#000000`.
     */
    private fun ensureReadableOnOled(argb: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(argb, hsv)
        if (hsv[2] < 0.72f) hsv[2] = 0.85f
        if (hsv[1] > 0.85f) hsv[1] = 0.78f
        return Color.HSVToColor(hsv)
    }
}
