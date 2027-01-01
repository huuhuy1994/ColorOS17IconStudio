package com.example.coloros17icon.core.pack

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.android.apksig.ApkSigner
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.NewAppWatcher
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.storage.IconStudioPrefs
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Calendar
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.security.auth.x500.X500Principal

/**
 * Tạo gói icon cá nhân ngay trên máy: mọi ứng dụng đang cài đều có icon, logo thật nằm trong khung kính theo
 * đúng kiểu đang chọn ở Studio. APK mẫu rỗng nằm trong assets; ở đây chỉ thay ảnh, thay bảng ánh xạ rồi ký lại.
 */
object PersonalPackBuilder {

    const val PACKAGE = NewAppWatcher.PACK_PACKAGE
    private const val TEMPLATE = "packtemplate.apk"
    private const val KEY_ALIAS = "coloros17_personal_pack"
    private const val ICON_SIZE = 288

    class PackException(message: String) : Exception(message)

    data class Result(val apk: File, val iconCount: Int)

    fun isInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    fun build(context: Context, apps: List<InstalledAppItem>, prefs: IconStudioPrefs, onProgress: (Int, Int) -> Unit): Result {
        val dir = File(context.cacheDir, "pack").apply { deleteRecursively(); mkdirs() }
        val template = File(dir, "template.apk")
        context.assets.open(TEMPLATE).use { i -> template.outputStream().use { o -> i.copyTo(o) } }
        val unsigned = File(dir, "unsigned.apk")
        val signed = File(dir, "ColorOS17-goi-ca-nhan.apk")
        val began = android.os.SystemClock.elapsedRealtime()
        val count = ZipFile(template).use { zip -> repack(context, zip, unsigned, apps, prefs, onProgress) }
        sign(unsigned, signed)
        android.util.Log.i("IconStudio", "Gói cá nhân: $count icon, ${signed.length() / 1024} KB, ${android.os.SystemClock.elapsedRealtime() - began} ms")
        template.delete()
        unsigned.delete()
        return Result(signed, count)
    }

    private fun repack(context: Context, zip: ZipFile, out: File, apps: List<InstalledAppItem>, prefs: IconStudioPrefs, onProgress: (Int, Int) -> Unit): Int {
        val slotPattern = Regex("res/.*/(s\\d{3}|ic_calendar_\\d{1,2})\\.[a-z]+")
        val slots = zip.entries().asSequence().mapNotNull { e -> slotPattern.matchEntire(e.name)?.let { it.groupValues[1] to e.name } }.toMap()
        val free = slots.keys.filter { it.startsWith("s") }.sorted().iterator()
        if (!free.hasNext()) throw PackException("Mẫu gói icon trong ứng dụng bị hỏng")

        val images = HashMap<String, ByteArray>()
        val entries = ArrayList<AppFilterXmlBuilder.Entry>()
        val calendars = ArrayList<Pair<String, String>>()
        val self = InstalledAppItem(context.packageName, "com.example.coloros17icon.ui.MainActivity", context.getString(R.string.app_name))
        val targets = apps.filterNot { it.isCloned } + self
        targets.forEachIndexed { i, app ->
            onProgress(i, targets.size)
            if (!free.hasNext()) return@forEachIndexed
            val bmp = runCatching { AppIconPipeline.render(context, app, prefs, ICON_SIZE) }.getOrNull() ?: return@forEachIndexed
            val slot = free.next()
            images[slots.getValue(slot)] = encode(bmp)
            bmp.recycle()
            entries += AppFilterXmlBuilder.Entry(app.packageName, app.activityName, slot)
            if (app.isCalendarApp) calendars += app.component to "ic_calendar_"
        }
        if (entries.isEmpty()) throw PackException("Không dựng được icon nào")
        if (calendars.isNotEmpty()) {
            val cfg = prefs.buildRenderConfig()
            for (d in 1..31) {
                val path = slots["ic_calendar_$d"] ?: continue
                val bmp = LiquidIconRenderer.renderCalendarDay(cfg, ICON_SIZE, d)
                images[path] = encode(bmp)
                bmp.recycle()
            }
        }
        onProgress(targets.size, targets.size)

        val filter = AppFilterXmlBuilder.appFilter(entries, calendars)
        val drawables = AppFilterXmlBuilder.drawables(entries, "Ứng dụng trên máy")
        val replaced = mapOf(
            "assets/appfilter.xml" to filter.toText().toByteArray(),
            "assets/drawable.xml" to drawables.toText().toByteArray(),
            "res/xml/appfilter.xml" to BinaryXml.encode(filter),
            "res/xml/drawable.xml" to BinaryXml.encode(drawables)
        ) + images

        ZipOutputStream(out.outputStream().buffered()).use { zos ->
            zip.entries().asSequence().forEach { e ->
                if (e.isDirectory || e.name.startsWith("META-INF/") || e.name.endsWith(".dex")) return@forEach
                val data = replaced[e.name] ?: zip.getInputStream(e).use { it.readBytes() }
                // resources.arsc bắt buộc không nén từ Android 11; apksig tự căn lề 4 byte.
                write(zos, e.name, data, stored = e.name == "resources.arsc" || e.name in images)
            }
        }
        return entries.size
    }

    private fun write(zos: ZipOutputStream, name: String, data: ByteArray, stored: Boolean) {
        val e = ZipEntry(name)
        e.time = 1_767_225_600_000L
        if (stored) {
            e.method = ZipEntry.STORED
            e.size = data.size.toLong()
            e.compressedSize = data.size.toLong()
            e.crc = CRC32().apply { update(data) }.value
        }
        zos.putNextEntry(e)
        zos.write(data)
        zos.closeEntry()
    }

    private fun encode(bmp: Bitmap): ByteArray = ByteArrayOutputStream(24 * 1024).also {
        @Suppress("DEPRECATION")
        bmp.compress(Bitmap.CompressFormat.WEBP, 94, it)
    }.toByteArray()

    /** Khoá riêng sinh trong Android Keystore của máy, không rời khỏi máy và không nằm trong mã nguồn. */
    private fun sign(input: File, output: File) {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!ks.containsAlias(KEY_ALIAS)) {
            val end = Calendar.getInstance().apply { add(Calendar.YEAR, 30) }.time
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setKeySize(2048)
                    .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                    .setCertificateSubject(X500Principal("CN=ColorOS 17 Icon Studio, O=Personal Pack"))
                    .setCertificateSerialNumber(BigInteger.valueOf(17))
                    .setCertificateNotAfter(end)
                    .build())
            }.generateKeyPair()
        }
        val key = ks.getKey(KEY_ALIAS, null) as PrivateKey
        val cert = ks.getCertificate(KEY_ALIAS) as X509Certificate
        ApkSigner.Builder(listOf(ApkSigner.SignerConfig.Builder("pack", key, listOf(cert)).build()))
            .setInputApk(input).setOutputApk(output)
            .setMinSdkVersion(26)
            .setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true).setV4SigningEnabled(false)
            .build().sign()
    }

    /** Đưa APK cho trình cài đặt của hệ thống; người dùng xác nhận một lần. */
    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(PACKAGE)
            setSize(apk.length())
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("pack.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val pi = PendingIntent.getBroadcast(context, id, Intent(context, PackInstallReceiver::class.java), flags)
            session.commit(pi.intentSender)
        }
    }

    /** Gói cũ ký bằng khoá khác (sau khi gỡ và cài lại Studio) thì phải gỡ gói cũ trước. */
    fun signatureMatches(context: Context): Boolean {
        if (!isInstalled(context)) return true
        val ks = runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) } }.getOrNull() ?: return true
        val mine = (ks.getCertificate(KEY_ALIAS) ?: return false).encoded
        @Suppress("DEPRECATION", "PackageManagerGetSignatures")
        val theirs = context.packageManager.getPackageInfo(PACKAGE, PackageManager.GET_SIGNATURES).signatures
        return theirs?.any { it.toByteArray().contentEquals(mine) } == true
    }
}

class PackInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        listener?.invoke(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty())
    }

    companion object {
        /** Màn hình đang mở nhận kết quả cài đặt. */
        @Volatile var listener: ((status: Int, message: String) -> Unit)? = null
    }
}
