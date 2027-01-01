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

/** Cập nhật cài đè từ GitHub Releases hoặc file APK trên máy; cùng khoá ký nên giữ nguyên dữ liệu và widget. */
object InAppUpdateManager {

    data class ReleaseInfo(
        val tagName: String,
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

    /**
     * So phiên bản theo từng số: "v4.0.0.41" mới hơn "4.0.0.39". Trước đây mã suy ra từ tag (30501) bị đem so
     * với versionCode thật (351xx) nên không bao giờ thấy bản mới.
     */
    fun isNewer(tag: String, currentVersionName: String): Boolean {
        val a = versionParts(tag)
        val b = versionParts(currentVersionName)
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    fun versionParts(version: String): List<Int> =
        Regex("\\d+(?:\\.\\d+)*").find(version)?.value.orEmpty().split('.').mapNotNull { it.toIntOrNull() }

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
            onResult(null, "Nhập đúng dạng chủ-tài-khoản/tên-kho")
            return
        }
        val currentName = getCurrentVersionInfo(context).first
        executor.execute {
            try {
                val apiUrl = URL("https://api.github.com/repos/$slug/releases/latest")
                val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 9000
                    readTimeout = 9000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "ColorOS17IconStudio-Updater")
                }
                val code = conn.responseCode
                if (code != 200) {
                    val why = when (code) {
                        404 -> "Kho này chưa có bản phát hành nào."
                        403, 429 -> "GitHub đang giới hạn lượt kiểm tra. Thử lại sau ít phút."
                        else -> "GitHub trả về lỗi $code."
                    }
                    mainHandler.post { onResult(null, why) }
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
                val info = ReleaseInfo(
                    tagName = tag,
                    apkDownloadUrl = apkUrl,
                    apkName = apkName,
                    notes = notes,
                    isNewer = apkUrl.isNotBlank() && isNewer(tag, currentName)
                )
                mainHandler.post { onResult(info, null) }
            } catch (e: Exception) {
                mainHandler.post { onResult(null, "Không kết nối được: ${e.localizedMessage ?: "Không thể kiểm tra"}") }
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
            onError("Bật quyền cài ứng dụng cho Icon Studio rồi bấm lại.")
            return
        }
        executor.execute {
            try {
                val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 25000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode != 200) throw IllegalStateException("máy chủ trả về lỗi ${conn.responseCode}")
                val total = conn.contentLengthLong
                val dir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
                val apkFile = File(dir, "coloros17_icon_studio_update.apk")
                if (apkFile.exists()) apkFile.delete()

                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buf = ByteArray(8192)
                        var read: Int
                        var done = 0L
                        var shown = -1
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            done += read
                            if (total > 0) {
                                val pct = ((done * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != shown) { shown = pct; mainHandler.post { onProgress(pct) } }
                            }
                        }
                    }
                }
                verifyIsThisApp(context, apkFile)
                mainHandler.post {
                    onProgress(100)
                    launchApkInstaller(context, apkFile)
                }
            } catch (e: Exception) {
                mainHandler.post { onError("Tải không xong: ${e.localizedMessage ?: "Thất bại"}") }
            }
        }
    }

    fun installLocalApkUri(context: Context, uri: Uri, onError: (String) -> Unit) {
        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            onError("Bật quyền cài ứng dụng cho Icon Studio rồi chọn lại file.")
            return
        }
        executor.execute {
            try {
                val dir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
                val apkFile = File(dir, "local_update.apk")
                if (apkFile.exists()) apkFile.delete()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(apkFile).use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("không đọc được file")
                verifyIsThisApp(context, apkFile)
                mainHandler.post { launchApkInstaller(context, apkFile) }
            } catch (e: Exception) {
                mainHandler.post { onError("Không cài được: ${e.localizedMessage ?: "Thất bại"}") }
            }
        }
    }

    /** Chặn cài nhầm file: phải đúng ứng dụng này. Chữ ký do hệ thống kiểm tra khi cài đè. */
    private fun verifyIsThisApp(context: Context, apk: File) {
        val info = context.packageManager.getPackageArchiveInfo(apk.path, 0)
            ?: throw IllegalStateException("file tải về không phải APK hợp lệ")
        check(info.packageName == context.packageName) { "đây là APK của ứng dụng khác (${info.packageName})" }
    }

    fun canRequestPackageInstalls(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
