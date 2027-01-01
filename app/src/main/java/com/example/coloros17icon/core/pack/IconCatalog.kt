package com.example.coloros17icon.core.pack

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.coloros17icon.R
import com.example.coloros17icon.core.render.GlassMath
import com.example.coloros17icon.core.render.IconArt
import com.example.coloros17icon.core.render.IconTone
import com.example.coloros17icon.core.storage.IconSource
import com.example.coloros17icon.core.storage.PerAppOverride
import org.json.JSONArray
import org.xmlpull.v1.XmlPullParser

/** Danh mục icon vẽ sẵn trong gói và bảng ánh xạ ứng dụng -> icon. */
object IconCatalog {

    data class Entry(
        val key: String,
        val label: String,
        val category: String,
        val top: Int,
        val bottom: Int,
        val tone: IconTone,
        /** Ứng dụng tải về: trên máy có logo thật nên mặc định dùng logo thật. Ứng dụng hệ thống giữ icon vẽ sẵn. */
        val usesRealLogo: Boolean,
        val packages: List<String>
    ) {
        val drawableName: String get() = "ic_app_$key"
        val glyphName: String get() = "gl_$key"
    }

    class Data(val entries: List<Entry>, val byComponent: Map<String, String>) {
        val byKey: Map<String, Entry> = entries.associateBy { it.key }
        val categories: List<String> = entries.map { it.category }.distinct()
        private val byPackage: Map<String, List<Entry>> =
            entries.flatMap { e -> e.packages.map { it to e } }.groupBy({ it.first }, { it.second })

        fun find(packageName: String, activityName: String): Entry? {
            byComponent["$packageName/$activityName"]?.let { return byKey[it] }
            val options = byPackage[packageName] ?: return null
            if (options.size == 1) return options[0]
            // Một gói chứa nhiều màn hình (Điện thoại + Danh bạ, Ảnh + Máy ảnh, hai khe SIM): phân biệt theo tên Activity.
            val act = activityName.lowercase()
            val wanted = when {
                options.any { it.key == "gallery" } -> if ("camera" in act) "camera" else "gallery"
                options.any { it.key == "sim_toolkit" } -> "sim_toolkit"
                "dial" in act || "call" in act -> "phone"
                "people" in act || "contact" in act.substringAfterLast('.') -> "contacts"
                else -> null
            }
            return options.firstOrNull { it.key == wanted }
        }

        /** Icon vẽ sẵn sẽ dùng cho ứng dụng này, hoặc null nếu dùng logo thật lấy từ máy. */
        fun choose(packageName: String, activityName: String, ov: PerAppOverride?, realLogos: Boolean): Entry? {
            ov?.catalogKey?.let { return byKey[it] }
            if (ov?.source == IconSource.DEVICE) return null
            val entry = find(packageName, activityName) ?: return null
            if (ov?.source == IconSource.PACK) return entry
            return if (entry.usesRealLogo && realLogos) null else entry
        }
    }

    @Volatile private var cached: Data? = null

    fun get(context: Context): Data = cached ?: synchronized(this) {
        cached ?: load(context.applicationContext).also { cached = it }
    }

    private fun load(context: Context): Data {
        val json = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
        return Data(parseEntries(json), readComponents(context))
    }

    fun parseEntries(json: String): List<Entry> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val pk = o.getJSONArray("pk")
            Entry(
                key = o.getString("k"), label = o.getString("n"), category = o.getString("c"),
                top = GlassMath.parseHexColorOrNull(o.getString("a"))!!,
                bottom = GlassMath.parseHexColorOrNull(o.getString("b"))!!,
                tone = when (o.getString("t")) { "light" -> IconTone.LIGHT; "dark" -> IconTone.DARK; else -> IconTone.COLOR },
                usesRealLogo = o.getBoolean("real"),
                packages = List(pk.length()) { pk.getString(it) }
            )
        }
    }

    private fun readComponents(context: Context): Map<String, String> {
        val out = HashMap<String, String>()
        val parser = context.resources.getXml(R.xml.appfilter)
        try {
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
                val comp = parser.getAttributeValue(null, "component") ?: continue
                val drawable = parser.getAttributeValue(null, "drawable") ?: continue
                out[comp.removePrefix("ComponentInfo{").removeSuffix("}")] = drawable.removePrefix("ic_app_")
            }
        } finally {
            parser.close()
        }
        return out
    }

    fun drawableId(context: Context, name: String): Int =
        context.resources.getIdentifier(name, "drawable", context.packageName)

    fun bitmap(context: Context, name: String): Bitmap? {
        val id = drawableId(context, name)
        if (id == 0) return null
        return BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
    }

    fun art(context: Context, entry: Entry): IconArt? {
        val glyph = bitmap(context, entry.glyphName)
        // Icon Lịch không có lớp nét rời: dùng ảnh hoàn chỉnh.
        val art = if (glyph == null) bitmap(context, entry.drawableName) else null
        if (glyph == null && art == null) return null
        return IconArt(glyph, true, art, entry.top, entry.bottom, entry.tone, isDarkGlyph = false, preferArtwork = false, sourceLabel = "Icon vẽ sẵn")
    }
}
