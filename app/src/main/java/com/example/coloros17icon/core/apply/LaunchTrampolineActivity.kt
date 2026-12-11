package com.example.coloros17icon.core.apply

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/**
 * Invisible zero-animation trampoline activity that immediately launches the target app
 * when a pinned ColorOS 17 shortcut or Glass Widget is tapped.
 */
class LaunchTrampolineActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent?.getStringExtra(EXTRA_TARGET_PACKAGE)
        if (!pkg.isNullOrBlank()) {
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
            } else {
                Toast.makeText(this, "Không tìm thấy ứng dụng: $pkg", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
    }
}
