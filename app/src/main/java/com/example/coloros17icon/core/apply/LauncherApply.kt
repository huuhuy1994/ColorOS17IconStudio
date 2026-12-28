package com.example.coloros17icon.core.apply

import android.content.Context
import android.content.Intent
import com.example.coloros17icon.core.apps.InstalledAppsRepository

/** Áp dụng gói icon: launcher nào có lệnh riêng thì gọi thẳng, ColorOS thì đưa về màn hình chính kèm hướng dẫn. */
object LauncherApply {

    enum class Kind { COLOROS, DIRECT, MANUAL }

    data class Target(val name: String, val kind: Kind, val intent: (String) -> Intent?)

    private val oplus = setOf("com.android.launcher", "com.oppo.launcher", "com.oplus.launcher", "net.oneplus.launcher", "com.coloros.launcher")

    fun current(context: Context): Target {
        val pkg = InstalledAppsRepository.defaultLauncherPackage(context)
        return when {
            pkg in oplus -> Target("ColorOS", Kind.COLOROS) { null }
            pkg == "com.teslacoilsw.launcher" -> Target("Nova Launcher", Kind.DIRECT) {
                Intent("com.teslacoilsw.launcher.APPLY_ICON_THEME").setPackage(pkg)
                    .putExtra("com.teslacoilsw.launcher.extra.ICON_THEME_TYPE", "GO")
                    .putExtra("com.teslacoilsw.launcher.extra.ICON_THEME_PACKAGE", it)
            }
            pkg.startsWith("ginlemon.") -> Target("Smart Launcher", Kind.DIRECT) {
                Intent("ginlemon.smartlauncher.setGSLTHEME").setPackage(pkg).putExtra("package", it)
            }
            pkg.contains("lawnchair") -> Target("Lawnchair", Kind.DIRECT) {
                Intent("ch.deletescape.lawnchair.APPLY_ICONS").setPackage(pkg).putExtra("packageName", it)
            }
            pkg == "bitpit.launcher" -> Target("Niagara", Kind.DIRECT) {
                Intent("bitpit.launcher.APPLY_ICONS").setPackage(pkg).putExtra("packageName", it)
            }
            pkg == "com.actionlauncher.playstore" -> Target("Action Launcher", Kind.DIRECT) {
                context.packageManager.getLaunchIntentForPackage(pkg)?.putExtra("apply_icon_pack", it)
            }
            else -> Target("launcher đang dùng", Kind.MANUAL) { null }
        }
    }

    /** Trả về false nếu launcher không nhận lệnh, khi đó giao diện hiện hướng dẫn thủ công. */
    fun apply(context: Context, target: Target, iconPack: String): Boolean {
        val intent = target.intent(iconPack) ?: return false
        return runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    fun goHome(context: Context) {
        context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
