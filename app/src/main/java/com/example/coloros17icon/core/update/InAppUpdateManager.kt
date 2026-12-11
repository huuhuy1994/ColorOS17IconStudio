package com.example.coloros17icon.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Seamless In-Place Auto-Updater (No-Uninstall):
 * - Signed with permanent `coloros17-icon-signing.jks` so updates overwrite directly
 *   without losing saved presets, profiles, per-app overrides, or home screen widgets.
 * - Supports both 1-tap GitHub Releases updates AND 1-tap local .APK file installation.
 */
object InAppUpdateManager {

    data class ReleaseInfo(
        val tagName: String,
        val versionCodeHint: Int,
        val apkDownloadUrl: String,
        val apkName: String,
        val notes: String,
        val isNewer: Boolean
    )

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun getCurrentVersionInfo(context: Context): Pair<String, Long> {
        return try {
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val verName = pi.versionName ?: "1.0.0"
            val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else {
                @Suppress("DEPRECATION")
                pi.versionCode.toLong()
            }
            verName to verCode
        } catch (_: Exception) {
            "1.0.0" to 10000L
        }
    }

    fun parseVersionCodeFromTag(tagName: String): Int {
        val parts = tagName.replace(Regex("[^0-9.]"), "").split(".").filter { it.isNotEmpty() }
        val major = parts.getOrNull(0)?.toIntOrNull() ?: 1
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return major * 10000 + minor * 100 + patch
    }

    fun normalizeRepoSlug(rawInput: String): String {
        val cleaned = rawInput.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
        val segments = cleaned.split("/").filter { it.isNotBlank() }
        return if (segments.size >= 2) "${segments[0]}/${segments[1]}" else ""
    }

    fun checkLatestRelease(
        context: Context,
        repoInput: String,
        onResult: (ReleaseInfo?, String?) -> Unit
    ) {
        val slug = normalizeRepoSlug(repoInput)
        if (slug.isEmpty()) {
            onResult(null, "Nhập đúng định dạng chủ-tài-khoản/tên-repo (vd: user/ColorOS17IconStudio)")
            return
        }
        val (_, currentVerCode) = getCurrentVersionInfo(context)
        executor.execute {
            try {
                val apiUrl = URL("https://api.github.com/repos/$slug/releases/latest")
                val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 9000
                    readTimeout = 9000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "ColorOS17IconStudio-Updater")
                }
                if (conn.responseCode != 200) {
                    mainHandler.post { onResult(null, "Chưa có bản Release trên GitHub (HTTP ${conn.responseCode})") }
                    return@execute
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "v1.0.0")
                val notes = json.optString("body", "Cập nhật mới.").take(300)
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkName = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val name = a.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true) && !name.contains("debug", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url", "")
                            apkName = name
                            break
                        }
                    }
                    if (apkUrl.isEmpty()) {
                        for (i in 0 until assets.length()) {
                            val a = assets.getJSONObject(i)
                            val name = a.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = a.optString("browser_download_url", "")
                                apkName = name
                                break
                            }
                        }
                    }
                }
                val serverCode = parseVersionCodeFromTag(tag)
                val info = ReleaseInfo(
                    tagName = tag,
                    versionCodeHint = serverCode,
                    apkDownloadUrl = apkUrl,
                    apkName = apkName,
                    notes = notes,
                    isNewer = serverCode > currentVerCode && apkUrl.isNotBlank()
                )
                mainHandler.post { onResult(info, null) }
            } catch (e: Exception) {
                mainHandler.post { onResult(null, "Lỗi kết nối: ${e.localizedMessage ?: "Không thể kiểm tra"}") }
            }
        }
    }

    fun downloadAndInstallInPlace(
        context: Context,
        downloadUrl: String,
        onProgress: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            onError("Hãy bật quyền 'Cài đặt ứng dụng không xác định' rồi bấm lại.")
            return
        }
        executor.execute {
            try {
                val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 25000
                    instanceFollowRedirects = true
                }
                val total = conn.contentLengthLong
                val dir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
                val apkFile = File(dir, "coloros17_icon_studio_update.apk")
                if (apkFile.exists()) apkFile.delete()

                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buf = ByteArray(8192)
                        var read: Int
                        var done = 0L
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            done += read
                            if (total > 0) {
                                val pct = ((done * 100L) / total).toInt().coerceIn(0, 100)
                                mainHandler.post { onProgress(pct) }
                            }
                        }
                    }
                }
                mainHandler.post {
                    onProgress(100)
                    launchApkInstaller(context, apkFile)
                }
            } catch (e: Exception) {
                mainHandler.post { onError("Lỗi tải APK: ${e.localizedMessage ?: "Thất bại"}") }
            }
        }
    }

    fun installLocalApkUri(context: Context, uri: Uri, onError: (String) -> Unit) {
        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            onError("Hãy cấp quyền cài đè APK cho ứng dụng rồi chọn lại file.")
            return
        }
        executor.execute {
            try {
                val dir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
                val apkFile = File(dir, "local_update.apk")
                if (apkFile.exists()) apkFile.delete()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(apkFile).use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Không đọc được file APK")
                mainHandler.post { launchApkInstaller(context, apkFile) }
            } catch (e: Exception) {
                mainHandler.post { onError("Lỗi cài APK cục bộ: ${e.localizedMessage ?: "Thất bại"}") }
            }
        }
    }

    private fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    private fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) {
            }
        }
    }

    private fun launchApkInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
