package com.example.coloros17icon.core.apply

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.coloros17icon.core.apps.InstalledAppItem

object ShortcutPinManager {

    fun pin(context: Context, app: InstalledAppItem, label: String, icon: Bitmap): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val name = label.ifBlank { app.label }
        val info = ShortcutInfoCompat.Builder(context, "cos17_${app.key.hashCode()}_${System.currentTimeMillis()}")
            .setShortLabel(name)
            .setLongLabel(name)
            .setIcon(IconCompat.createWithBitmap(icon))
            .setIntent(LaunchTrampolineActivity.intent(context, app).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            .build()
        return runCatching { ShortcutManagerCompat.requestPinShortcut(context, info, null) }.getOrDefault(false)
    }
}
