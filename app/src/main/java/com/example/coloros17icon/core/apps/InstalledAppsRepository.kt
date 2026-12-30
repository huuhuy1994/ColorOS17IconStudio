package com.example.coloros17icon.core.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.DisplayMetrics
import java.text.Normalizer

enum class AppFilterGroup(val label: String) {
    ALL("Tất cả"),
    UNCOVERED("Chưa có icon"),
    SYSTEM("Hệ thống"),
    SOCIAL("Mạng xã hội"),
    GAMES("Game"),
    CUSTOMIZED("Đã tùy chỉnh")
}

data class InstalledAppItem(
    val packageName: String,
    val activityName: String,
    val label: String,
    val androidCategory: Int = ApplicationInfo.CATEGORY_UNDEFINED,
    val isSystemApp: Boolean = false,
    val isGame: Boolean = false,
    /** Số hiệu hồ sơ của bản nhân bản/công việc; -1 là người dùng chính. */
    val userSerial: Long = -1L
) {
    val isCloned: Boolean get() = userSerial >= 0
    val component: String get() = "$packageName/$activityName"
    val key: String get() = if (isCloned) "$component#$userSerial" else component
    val componentInfo: String get() = "ComponentInfo{$component}"
    val isCalendarApp: Boolean get() = packageName in CALENDARS
    val isClockApp: Boolean get() = packageName in CLOCKS

    companion object {
        private val CALENDARS = setOf(
            "com.google.android.calendar", "com.coloros.calendar", "com.oplus.calendar",
            "com.android.calendar", "com.samsung.android.calendar", "com.oneplus.calendar"
        )
        private val CLOCKS = setOf(
            "com.coloros.alarmclock", "com.oplus.alarmclock", "com.google.android.deskclock",
            "com.android.deskclock", "com.oneplus.deskclock", "com.sec.android.app.clockpackage"
        )
    }
}

object InstalledAppsRepository {

    private val socialHints = listOf(
        "zing.zalo", "com.facebook.katana", "com.facebook.orca", "instagram", "whatsapp", "telegram", "twitter",
        "discord", "ugc.trill", "musically", "snapchat", "reddit", "linecorp", "tencent.mm", "pinterest", "viber", "threads"
    )

    fun loadAllLaunchableApps(context: Context): List<InstalledAppItem> {
        val results = LinkedHashMap<String, InstalledAppItem>()
        val la = context.getSystemService(LauncherApps::class.java)
        val um = context.getSystemService(UserManager::class.java)
        val me = Process.myUserHandle()
        val profiles = runCatching { la.profiles }.getOrDefault(listOf(me)).ifEmpty { listOf(me) }
        for (user in profiles) {
            val serial = if (user == me) -1L else um.getSerialNumberForUser(user)
            val list = runCatching { la.getActivityList(null, user) }.getOrNull().orEmpty()
            for (info in list) {
                if (info.applicationInfo.packageName == context.packageName) continue
                val item = info.toItem(context, serial)
                results.putIfAbsent(item.key, item)
            }
        }
        return results.values.sortedWith(compareBy({ fold(it.label) }, { it.key }))
    }

    private fun LauncherActivityInfo.toItem(context: Context, serial: Long): InstalledAppItem {
        val ai = applicationInfo
        val name = label?.toString()?.trim().orEmpty().ifEmpty { ai.packageName }
        @Suppress("DEPRECATION")
        val game = ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        return InstalledAppItem(
            packageName = ai.packageName,
            activityName = componentName.className,
            label = if (serial >= 0) "$name (Kép)" else name,
            androidCategory = ai.category,
            isSystemApp = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            isGame = game,
            userSerial = serial
    )
    }

    /** Tìm lại một ứng dụng đã lưu theo khoá, hoặc chỉ theo tên gói (dữ liệu của bản cũ). */
    fun resolve(context: Context, keyOrPackage: String): InstalledAppItem? {
        val serial = keyOrPackage.substringAfter('#', "").toLongOrNull() ?: -1L
        val comp = keyOrPackage.substringBefore('#')
        val pkg = comp.substringBefore('/')
        val act = comp.substringAfter('/', "")
        val la = context.getSystemService(LauncherApps::class.java)
        val user = userFor(context, serial) ?: return null
        val list = runCatching { la.getActivityList(pkg, user) }.getOrNull().orEmpty()
        val info = list.firstOrNull { it.componentName.className == act } ?: list.firstOrNull() ?: return null
        return info.toItem(context, serial)
    }

    fun userFor(context: Context, serial: Long): UserHandle? =
        if (serial < 0) Process.myUserHandle() else context.getSystemService(UserManager::class.java).getUserForSerialNumber(serial)

    /** Biểu tượng gốc; ứng dụng không có hoặc không đọc được thì là hình người máy mặc định của Android. */
    fun loadDrawable(context: Context, app: InstalledAppItem): Drawable = ownDrawable(context, app) ?: context.packageManager.defaultActivityIcon

    /**
     * Biểu tượng gốc theo đúng Activity, không phải theo gói: Điện thoại và Danh bạ cùng gói vẫn khác nhau.
     * Trả về null nếu ứng dụng không khai báo biểu tượng hoặc tệp hình bị hỏng.
     */
    fun ownDrawable(context: Context, app: InstalledAppItem): Drawable? {
        val pm = context.packageManager
        val cn = ComponentName(app.packageName, app.activityName)
        runCatching {
            val ai = pm.getActivityInfo(cn, 0)
            val res = pm.getResourcesForApplication(ai.applicationInfo)
            for (id in setOf(ai.iconResource, ai.applicationInfo.icon)) {
                if (id == 0) continue
                // getActivityIcon trả về hình người máy khi tệp hỏng, nên chỉ đọc thẳng từ tài nguyên. Mật độ 0 là của máy.
                for (density in intArrayOf(DisplayMetrics.DENSITY_XXXHIGH, 0)) {
                    runCatching { res.getDrawableForDensity(id, density, null) }.getOrNull()?.let { return it }
                }
            }
        }
        if (app.isCloned) {
            runCatching {
                val user = userFor(context, app.userSerial) ?: return@runCatching
                val la = context.getSystemService(LauncherApps::class.java)
                la.getActivityList(app.packageName, user).firstOrNull()?.getIcon(DisplayMetrics.DENSITY_XXXHIGH)?.let { return it }
            }
        }
        return null
    }

    private val FAVORITES = listOf(
        "dialer", "com.android.contacts", "mms", "camera", "zing.zalo", "facebook.katana", "youtube", "android.gm", "gallery", "photos",
        "com.android.settings", "messaging", "chrome", "maps", "calendar", "clock", "calculator", "vending", "filemanager", "documentsui"
    )

    /** Ứng dụng hay dùng đứng trước, bỏ ứng dụng nhân bản. */
    fun byFavorite(apps: List<InstalledAppItem>): List<InstalledAppItem> =
        apps.filterNot { it.isCloned }.sortedBy { a -> FAVORITES.indexOfFirst { it in a.packageName }.let { if (it < 0) 99 else it } }

    /** Bốn ứng dụng của thư mục kính; chưa chọn thì lấy bốn ứng dụng hay dùng để widget không bao giờ trống. */
    fun folderKeys(chosen: List<String>, apps: () -> List<InstalledAppItem>): List<String> =
        chosen.ifEmpty { byFavorite(apps()).take(4).map { it.key } }

    fun launchablePackages(context: Context): Set<String> {
        val la = context.getSystemService(LauncherApps::class.java)
        return runCatching { la.getActivityList(null, Process.myUserHandle()).map { it.applicationInfo.packageName }.toSet() }
            .getOrDefault(emptySet())
    }

    fun launchIntentExists(context: Context, pkg: String): Boolean = context.packageManager.getLaunchIntentForPackage(pkg) != null

    fun defaultLauncherPackage(context: Context): String {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName.orEmpty()
    }

    fun matchesFilter(app: InstalledAppItem, filter: AppFilterGroup, customized: Set<String>, covered: (InstalledAppItem) -> Boolean): Boolean = when (filter) {
        AppFilterGroup.ALL -> true
        AppFilterGroup.UNCOVERED -> !covered(app)
        AppFilterGroup.SYSTEM -> app.isSystemApp
        AppFilterGroup.SOCIAL -> app.androidCategory == ApplicationInfo.CATEGORY_SOCIAL || socialHints.any { it in app.packageName.lowercase() }
        AppFilterGroup.GAMES -> app.isGame
        AppFilterGroup.CUSTOMIZED -> app.key in customized || app.packageName in customized
    }

    private val marks = Regex("\\p{Mn}+")

    /** Bỏ dấu tiếng Việt để tìm "dien thoai" ra "Điện thoại". */
    fun fold(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(marks, "").replace('đ', 'd')

    fun matchesQuery(app: InstalledAppItem, foldedQuery: String): Boolean =
        foldedQuery.isEmpty() || foldedQuery in fold(app.label) || foldedQuery in app.packageName.lowercase()
}
