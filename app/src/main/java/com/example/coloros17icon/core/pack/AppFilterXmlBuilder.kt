package com.example.coloros17icon.core.pack

import com.example.coloros17icon.core.apps.InstalledAppsRepository

/** Sinh appfilter.xml và drawable.xml chuẩn icon pack, ở dạng chữ (assets) và cây phần tử (res/xml). */
object AppFilterXmlBuilder {

    data class Entry(val packageName: String, val activityName: String, val drawableName: String)

    /** Tên drawable duy nhất cho từng Activity: hai ứng dụng cùng gói không bao giờ đè nhau. */
    class NameAllocator {
        private val used = HashSet<String>()
        fun allocate(label: String, packageName: String): String {
            val base = sanitize(InstalledAppsRepository.fold(label)).trim('_').ifBlank { sanitize(packageName) }.take(48)
            val safe = if (base.first().isLetter()) base else "app_$base"
            var name = safe
            var n = 2
            while (!used.add(name)) name = "${safe}_${n++}"
            return name
        }
    }

    fun sanitize(text: String): String = text.lowercase().replace(Regex("[^a-z0-9_]+"), "_")

    fun appFilter(entries: List<Entry>, calendars: List<Pair<String, String>> = emptyList()): Xml = Xml("resources").apply {
        child("iconback", "img1" to "iconback")
        child("iconmask", "img1" to "iconmask")
        child("iconupon", "img1" to "iconupon")
        child("scale", "factor" to "1.0")
        entries.forEach { child("item", "component" to "ComponentInfo{${it.packageName}/${it.activityName}}", "drawable" to it.drawableName) }
        calendars.forEach { (component, prefix) -> child("calendar", "component" to "ComponentInfo{$component}", "prefix" to prefix) }
    }

    fun drawables(entries: List<Entry>, title: String): Xml = Xml("resources").apply {
        child("category", "title" to title)
        entries.map { it.drawableName }.distinct().forEach { child("item", "drawable" to it) }
    }
}

/** Cây XML tối giản: chỉ cần thẻ và thuộc tính chữ. */
class Xml(val name: String, val attrs: List<Pair<String, String>> = emptyList()) {
    val children = ArrayList<Xml>()

    fun child(name: String, vararg attrs: Pair<String, String>) { children.add(Xml(name, attrs.toList())) }

    fun toText(): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        write(this, 0)
    }

    private fun write(sb: StringBuilder, depth: Int) {
        repeat(depth) { sb.append("    ") }
        sb.append('<').append(name)
        attrs.forEach { (k, v) -> sb.append(' ').append(k).append("=\"").append(escape(v)).append('"') }
        if (children.isEmpty()) { sb.append(" />\n"); return }
        sb.append(">\n")
        children.forEach { it.write(sb, depth + 1) }
        repeat(depth) { sb.append("    ") }
        sb.append("</").append(name).append(">\n")
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
}
