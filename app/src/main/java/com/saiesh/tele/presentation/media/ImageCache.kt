package com.saiesh.tele.presentation.media

import android.graphics.Bitmap
import android.util.LruCache

object ImageCache {
    private const val MAX_MINI_CACHE_BYTES = 5 * 1024 * 1024

    private val miniCache =
        object : LruCache<Pair<Long, Long>, Bitmap>(MAX_MINI_CACHE_BYTES) {
            override fun sizeOf(
                key: Pair<Long, Long>,
                bitmap: Bitmap,
            ): Int = bitmap.byteCount
        }

    fun getMini(key: Pair<Long, Long>): Bitmap? = miniCache.get(key)

    fun putMini(
        key: Pair<Long, Long>,
        bitmap: Bitmap,
    ) {
        if (miniCache.get(key) == null) {
            miniCache.put(key, bitmap)
        }
    }
}
