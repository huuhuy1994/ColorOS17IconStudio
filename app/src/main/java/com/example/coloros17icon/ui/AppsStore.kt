package com.example.coloros17icon.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import java.util.concurrent.Executors

/** Danh sách ứng dụng dùng chung cho mọi màn hình trong tiến trình. */
object AppsStore {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val listeners = LinkedHashSet<(List<InstalledAppItem>) -> Unit>()

    var apps: List<InstalledAppItem> = emptyList()
        private set

    fun observe(listener: (List<InstalledAppItem>) -> Unit) {
        listeners += listener
        if (apps.isNotEmpty()) listener(apps)
    }

    fun remove(listener: (List<InstalledAppItem>) -> Unit) { listeners -= listener }

    fun refresh(context: Context) {
        val app = context.applicationContext
        io.execute {
            val loaded = InstalledAppsRepository.loadAllLaunchableApps(app)
            main.post {
                if (loaded == apps) return@post
                apps = loaded
                listeners.toList().forEach { it(loaded) }
            }
        }
    }
}
