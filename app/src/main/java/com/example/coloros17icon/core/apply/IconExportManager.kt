package com.example.coloros17icon.core.apply

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apps.UniversalIconNormalizer
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.storage.IconStudioPrefs
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object IconExportManager {

    /**
     * Saves transparent PNG directly to Pictures/ColorOS17Icons/ (MediaStore API)
     * so ColorOS Launcher's native "Edit Icon -> Gallery" picks it up immediately.
     */
    fun savePngToGallery(context: Context, bitmap: Bitmap, fileBaseName: String): Uri? {
        val safeName = fileBaseName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val fileName = "${safeName}_coloros17.png"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ColorOS17Icons")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                uri
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "ColorOS17Icons"
                )
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Uri.fromFile(file)
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Exports a complete Launcher Icon Pack .ZIP (PNGs + appfilter.xml + drawable.xml)
     * to a user-selected SAF Uri.
     */
    fun exportIconPackZip(
        context: Context,
        targetUri: Uri,
        apps: List<InstalledAppItem>,
        prefs: IconStudioPrefs,
        onProgress: (done: Int, total: Int) -> Unit
    ): Int {
        val size = prefs.exportResolutionPx
        val entries = ArrayList<AppFilterXmlBuilder.Entry>(apps.size)
        var exported = 0

        context.contentResolver.openOutputStream(targetUri)?.use { os ->
            ZipOutputStream(os).use { zos ->
                apps.forEachIndexed { idx, app ->
                    val drawable = InstalledAppsRepository.loadAppDrawable(context, app.packageName)
                    if (drawable != null) {
                        val ov = prefs.getPerAppOverride(app.packageName)
                        val cfg = prefs.buildRenderConfig(ov, showCloneBadge = app.isClonedOrWork)
                        val bmp = when {
                            app.isCalendarApp -> LiquidIconRenderer.renderDynamicCalendarIcon(cfg, size)
                            app.isClockApp -> LiquidIconRenderer.renderDynamicClockIcon(cfg, size)
                            else -> {
                                val norm = UniversalIconNormalizer.extractAndNormalize(drawable, app.isGame)
                                LiquidIconRenderer.renderIcon(norm, cfg, size, app.androidCategory)
                            }
                        }
                        val drName = AppFilterXmlBuilder.sanitizeDrawableName(app.packageName)
                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                        zos.putNextEntry(ZipEntry("res/drawable-nodpi/$drName.png"))
                        zos.write(baos.toByteArray())
                        zos.closeEntry()

                        entries.add(AppFilterXmlBuilder.Entry(app.packageName, app.activityName, drName))
                        exported++
                    }
                    onProgress(idx + 1, apps.size)
                }

                // Write standard appfilter.xml and drawable.xml
                zos.putNextEntry(ZipEntry("assets/appfilter.xml"))
                zos.write(AppFilterXmlBuilder.buildAppFilterXml(entries).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("assets/drawable.xml"))
                zos.write(AppFilterXmlBuilder.buildDrawableXml(entries).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return exported
    }
}
