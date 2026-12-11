package com.example.coloros17icon.core.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.UserManager

enum class AppFilterGroup(val label: String) {
    ALL("Tất cả"),
    SYSTEM("Hệ thống"),
    GOOGLE_AI("Google & AI"),
    SOCIAL("Mạng xã hội"),
    GAMES("Game"),
    CUSTOMIZED("Đã tùy biến")
}

data class InstalledAppItem(
    val packageName: String,
    val activityName: String,
    val label: String,
    val androidCategory: Int,
    val isSystemApp: Boolean,
    val isGame: Boolean,
    val isClonedOrWork: Boolean,
    val isCalendarApp: Boolean,
    val isClockApp: Boolean
) {
    val componentKey: String
        get() = "ComponentInfo{$packageName/$activityName}"
}

object InstalledAppsRepository {

    private val googleAiHints = listOf(
        "com.google.", "com.openai.", "com.anthropic.", "ai.perplexity.",
        "com.github.", "com.microsoft.", "notion.id", "com.figma."
    )

    private val socialHints = listOf(
        "zing.zalo", "facebook", "instagram", "whatsapp", "telegram", "twitter",
        "discord", "tiktok", "musically", "snapchat", "reddit", "line", "wechat", "threads"
    )

    fun loadAllLaunchableApps(context: Context): List<InstalledAppItem> {
        val pm = context.packageManager
        val results = LinkedHashMap<String, InstalledAppItem>()

        // 1. Query standard main launcher activities
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        for (ri in resolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName ?: continue
            val act = ai.name ?: continue
            if (pkg == context.packageName) continue
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val appInfo = ai.applicationInfo
            val cat = appInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
            val isSys = ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0
            val isGame = cat == ApplicationInfo.CATEGORY_GAME ||
                ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_IS_GAME) != 0
            val lower = pkg.lowercase()
            results["$pkg/$act"] = InstalledAppItem(
                packageName = pkg,
                activityName = act,
                label = label,
                androidCategory = cat,
                isSystemApp = isSys,
                isGame = isGame,
                isClonedOrWork = false,
                isCalendarApp = lower.contains("calendar"),
                isClockApp = lower.contains("deskclock") || lower.contains("alarmclock") || lower.endsWith(".clock")
            )
        }

        // 2. Detect Cloned / Work Profile apps via LauncherApps
        try {
            val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            val myUser = Process.myUserHandle()
            um?.userProfiles?.forEach { profile ->
                if (profile != myUser && la != null) {
                    la.getActivityList(null, profile).forEach { info ->
                        val pkg = info.applicationInfo.packageName
                        val key = "$pkg#clone"
                        if (!results.containsKey(key)) {
                            val cat = info.applicationInfo.category
                            val isGame = cat == ApplicationInfo.CATEGORY_GAME
                            results[key] = InstalledAppItem(
                                packageName = pkg,
                                activityName = info.componentName.className,
                                label = "${info.label} (Kép)",
                                androidCategory = cat,
                                isSystemApp = false,
                                isGame = isGame,
                                isClonedOrWork = true,
                                isCalendarApp = false,
                                isClockApp = false
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        return results.values.sortedBy { it.label.lowercase() }
    }

    fun loadAppDrawable(context: Context, packageName: String): Drawable? {
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Throwable) {
            null
        }
    }

    fun matchesFilter(app: InstalledAppItem, filter: AppFilterGroup, customizedPackages: Set<String>): Boolean {
        val lower = app.packageName.lowercase()
        return when (filter) {
            AppFilterGroup.ALL -> true
            AppFilterGroup.SYSTEM -> app.isSystemApp
            AppFilterGroup.GOOGLE_AI -> googleAiHints.any { lower.contains(it) }
            AppFilterGroup.SOCIAL -> app.androidCategory == ApplicationInfo.CATEGORY_SOCIAL ||
                socialHints.any { lower.contains(it) }
            AppFilterGroup.GAMES -> app.isGame
            AppFilterGroup.CUSTOMIZED -> customizedPackages.contains(app.packageName)
        }
    }
}
