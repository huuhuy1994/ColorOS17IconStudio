package com.example.coloros17icon.core.apply

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.pack.AppFilterXmlBuilder
import com.example.coloros17icon.core.storage.IconStudioPrefs
import java.io.File
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object IconExportManager {

    const val FOLDER = "ColorOS17Icons"

    /** Lưu PNG nền trong suốt vào Pictures/ColorOS17Icons. Gọi từ luồng nền. */
    fun savePng(context: Context, bitmap: Bitmap, baseName: String): Uri? = runCatching {
        val fileName = "${baseName}_coloros17.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$FOLDER")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            val ok = runCatching {
                resolver.openOutputStream(uri)!!.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            }.isSuccess
            if (!ok) { resolver.delete(uri, null, null); return null }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), FOLDER)
            dir.mkdirs()
            val file = File(dir, fileName)
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("image/png"), null)
            Uri.fromFile(file)
        }
    }.getOrNull()

    fun saveAll(context: Context, apps: List<InstalledAppItem>, prefs: IconStudioPrefs, onProgress: (Int, Int) -> Unit): Int {
        val names = AppFilterXmlBuilder.NameAllocator()
        var ok = 0
        apps.forEachIndexed { i, app ->
            onProgress(i, apps.size)
            val bmp = runCatching { AppIconPipeline.render(context, app, prefs, prefs.exportResolutionPx) }.getOrNull()
            if (bmp != null) {
                if (savePng(context, bmp, names.allocate(app.label, app.packageName)) != null) ok++
                bmp.recycle()
            }
        }
        return ok
    }

    /** Xuất ZIP nguyên liệu icon pack: PNG + appfilter.xml + drawable.xml. */
    fun exportZip(context: Context, target: Uri, apps: List<InstalledAppItem>, prefs: IconStudioPrefs, onProgress: (Int, Int) -> Unit): Int {
        val names = AppFilterXmlBuilder.NameAllocator()
        val entries = ArrayList<AppFilterXmlBuilder.Entry>(apps.size)
        val stream = context.contentResolver.openOutputStream(target) ?: error("Không mở được file đích")
        ZipOutputStream(stream.buffered()).use { zos ->
            zos.setLevel(Deflater.BEST_SPEED)
            apps.forEachIndexed { i, app ->
                onProgress(i, apps.size)
                val bmp = runCatching { AppIconPipeline.render(context, app, prefs, prefs.exportResolutionPx) }.getOrNull() ?: return@forEachIndexed
                val name = names.allocate(app.label, app.packageName)
                zos.putNextEntry(ZipEntry("res/drawable-nodpi/$name.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 100, zos)
                zos.closeEntry()
                bmp.recycle()
                // Bản nhân bản dùng chung Activity với bản gốc nên chỉ xuất ảnh, không ghi vào bảng ánh xạ.
                if (!app.isCloned) entries += AppFilterXmlBuilder.Entry(app.packageName, app.activityName, name)
            }
            zos.putNextEntry(ZipEntry("assets/appfilter.xml"))
            zos.write(AppFilterXmlBuilder.appFilter(entries).toText().toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("assets/drawable.xml"))
            zos.write(AppFilterXmlBuilder.drawables(entries, "ColorOS 17").toText().toByteArray())
            zos.closeEntry()
        }
        return entries.size
    }
}
