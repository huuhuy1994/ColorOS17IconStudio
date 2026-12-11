package com.example.coloros17icon.core.apply

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

object ShortcutPinManager {

    fun pinAppShortcut(
        context: Context,
        targetPackage: String,
        displayLabel: String,
        iconBitmap: Bitmap
    ): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false

        val launchIntent = Intent(context, LaunchTrampolineActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(LaunchTrampolineActivity.EXTRA_TARGET_PACKAGE, targetPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        // Allow minimal blank label via zero-width space if user wants ultra-clean home screen
        val safeLabel = displayLabel.ifBlank { "\u200B" }
        val shortcutId = "cos17_${targetPackage}_${System.currentTimeMillis()}"

        val info = ShortcutInfoCompat.Builder(context, shortcutId)
            .setShortLabel(safeLabel)
            .setLongLabel(safeLabel)
            .setIcon(IconCompat.createWithBitmap(iconBitmap))
            .setIntent(launchIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }
}
