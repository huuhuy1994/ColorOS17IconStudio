package com.example.coloros17icon

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.example.coloros17icon.core.apps.NewAppInstallReceiver
import com.example.coloros17icon.core.apps.NewAppWatcher
import com.example.coloros17icon.core.storage.IconStudioPrefs

class IconStudioApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val prefs = IconStudioPrefs(this)
        applyNightMode(prefs.appUiThemeMode)
        // PACKAGE_ADDED chỉ còn tới được receiver đăng ký lúc chạy; lượt quét định kỳ lo phần còn lại.
        ContextCompat.registerReceiver(this, NewAppInstallReceiver(), IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        NewAppWatcher.schedule(this, prefs.autoDetectNewApps)
    }

    companion object {
        fun applyNightMode(mode: Int) = AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                1 -> AppCompatDelegate.MODE_NIGHT_NO
                2 -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
