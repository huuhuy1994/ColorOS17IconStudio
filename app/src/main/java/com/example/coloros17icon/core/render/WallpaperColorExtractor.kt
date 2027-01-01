package com.example.coloros17icon.core.render

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.SystemClock

/** Màu chủ đạo của hình nền (Android 8.1+), không cần quyền đọc bộ nhớ. */
object WallpaperColorExtractor {

    @Volatile private var cached: Int? = null
    @Volatile private var cachedAt = 0L

    fun getWallpaperAccentArgb(context: Context, fallbackHex: String = "#2F80ED"): Int {
        val fallback = GlassMath.parseHexColorOrNull(fallbackHex) ?: 0xFF2F80ED.toInt()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return fallback
        val now = SystemClock.elapsedRealtime()
        cached?.let { if (now - cachedAt < 10_000) return it }
        val color = runCatching {
            WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
        }.getOrNull() ?: return fallback
        cached = color
        cachedAt = now
        return color
    }
}
