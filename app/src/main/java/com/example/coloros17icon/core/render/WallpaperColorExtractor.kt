package com.example.coloros17icon.core.render

import android.app.WallpaperManager
import android.content.Context
import android.os.Build

/**
 * Extracts dominant accent tint from live device wallpaper (Android 8.1+ WallpaperColors API)
 * without requiring READ_EXTERNAL_STORAGE.
 */
object WallpaperColorExtractor {

    fun getWallpaperAccentArgb(context: Context, fallbackHex: String = "#2F80ED"): Int {
        val fallback = GlassMath.parseHexColorOrNull(fallbackHex) ?: 0xFF2F80ED.toInt()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val wm = WallpaperManager.getInstance(context)
                val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                colors?.primaryColor?.toArgb() ?: colors?.secondaryColor?.toArgb() ?: fallback
            } else {
                fallback
            }
        } catch (_: Throwable) {
            fallback
        }
    }
}
