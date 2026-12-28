package com.example.coloros17icon.core.apply

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository

/** Màn hình trong suốt mở đúng ứng dụng khi chạm lối tắt hoặc widget, kể cả bản nhân bản. */
class LaunchTrampolineActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = intent?.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        if (target.isNotBlank() && !launch(target)) {
            Toast.makeText(this, "Ứng dụng này không còn trên máy", Toast.LENGTH_SHORT).show()
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun launch(target: String): Boolean {
        val app = InstalledAppsRepository.resolve(this, target) ?: return false
        val user = InstalledAppsRepository.userFor(this, app.userSerial) ?: return false
        return runCatching {
            getSystemService(LauncherApps::class.java)
                .startMainActivity(ComponentName(app.packageName, app.activityName), user, intent.sourceBounds, null)
        }.isSuccess
    }

    companion object {
        /** Giữ tên cũ để lối tắt đã ghim từ bản trước vẫn chạy; giá trị có thể là tên gói hoặc khoá đầy đủ. */
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"

        fun intent(context: Context, appKey: String): Intent = Intent(context, LaunchTrampolineActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(EXTRA_TARGET_PACKAGE, appKey)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

        fun intent(context: Context, app: InstalledAppItem): Intent = intent(context, app.key)
    }
}
