package com.example.coloros17icon.ui.adapter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apps.UniversalIconNormalizer
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.storage.IconStudioPrefs
import java.util.concurrent.Executors

class AppGridAdapter(
    private val context: Context,
    private val prefs: IconStudioPrefs,
    private val onAppClick: (InstalledAppItem) -> Unit,
    private val onSelectionChanged: (Set<String>) -> Unit
) : RecyclerView.Adapter<AppGridAdapter.VH>() {

    private var items: List<InstalledAppItem> = emptyList()
    private val selectedPackages = LinkedHashSet<String>()
    private var multiSelectMode: Boolean = false
    private var isUiDark: Boolean = false
    private var renderEpoch: Int = 0

    private val renderExecutor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val iconCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun submitList(newItems: List<InstalledAppItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun setUiDark(dark: Boolean) {
        if (isUiDark != dark) {
            isUiDark = dark
            notifyDataSetChanged()
        }
    }

    fun invalidateRenderedIcons() {
        renderEpoch++
        iconCache.evictAll()
        notifyDataSetChanged()
    }

    fun setMultiSelectMode(enabled: Boolean) {
        multiSelectMode = enabled
        if (!enabled) selectedPackages.clear()
        onSelectionChanged(selectedPackages.toSet())
        notifyDataSetChanged()
    }

    fun isMultiSelectActive(): Boolean = multiSelectMode

    fun selectAllVisible() {
        multiSelectMode = true
        selectedPackages.addAll(items.map { it.packageName })
        onSelectionChanged(selectedPackages.toSet())
        notifyDataSetChanged()
    }

    fun clearSelection() {
        selectedPackages.clear()
        multiSelectMode = false
        onSelectionChanged(emptySet())
        notifyDataSetChanged()
    }

    fun getSelectedPackages(): Set<String> = selectedPackages.toSet()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app_tile, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val app = items[position]
        val cacheKey = "${renderEpoch}_${app.packageName}"
        holder.boundKey = cacheKey
        holder.tvName.text = app.label
        holder.tvName.setTextColor(if (isUiDark) Color.parseColor("#E9F0FF") else Color.parseColor("#18253A"))

        val selected = selectedPackages.contains(app.packageName)
        holder.tvCheck.visibility = if (multiSelectMode) View.VISIBLE else View.GONE
        holder.tvCheck.text = if (selected) "✓" else ""
        holder.tvCheck.setBackgroundResource(if (selected) R.drawable.glass_accent_btn else if (isUiDark) R.drawable.glass_pill_dark else R.drawable.glass_pill_light)

        val cached = iconCache.get(cacheKey)
        if (cached != null) {
            holder.ivIcon.setImageBitmap(cached)
        } else {
            holder.ivIcon.setImageResource(R.mipmap.ic_launcher)
            val epochSnap = renderEpoch
            renderExecutor.execute {
                val bmp = renderThumbnail(app)
                if (bmp != null && epochSnap == renderEpoch) {
                    iconCache.put(cacheKey, bmp)
                    mainHandler.post {
                        if (holder.boundKey == cacheKey) {
                            holder.ivIcon.setImageBitmap(bmp)
                        }
                    }
                }
            }
        }

        holder.itemView.setOnClickListener {
            if (multiSelectMode) {
                toggleSelection(app.packageName, position)
            } else {
                onAppClick(app)
            }
        }

        holder.itemView.setOnLongClickListener {
            if (!multiSelectMode) multiSelectMode = true
            toggleSelection(app.packageName, position)
            true
        }
    }

    private fun toggleSelection(pkg: String, position: Int) {
        if (selectedPackages.contains(pkg)) selectedPackages.remove(pkg) else selectedPackages.add(pkg)
        if (selectedPackages.isEmpty()) multiSelectMode = false
        onSelectionChanged(selectedPackages.toSet())
        notifyItemChanged(position)
    }

    private fun renderThumbnail(app: InstalledAppItem): Bitmap? {
        return try {
            val dr = InstalledAppsRepository.loadAppDrawable(context, app.packageName) ?: return null
            val ov = prefs.getPerAppOverride(app.packageName)
            val cfg = prefs.buildRenderConfig(ov, showCloneBadge = app.isClonedOrWork)
            when {
                app.isCalendarApp -> LiquidIconRenderer.renderDynamicCalendarIcon(cfg, 160)
                app.isClockApp -> LiquidIconRenderer.renderDynamicClockIcon(cfg, 160)
                else -> {
                    val norm = UniversalIconNormalizer.extractAndNormalize(dr, app.isGame)
                    LiquidIconRenderer.renderIcon(norm, cfg, 160, app.androidCategory)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivIcon: ImageView = itemView.findViewById(R.id.iv_tile_icon)
        val tvName: TextView = itemView.findViewById(R.id.tv_tile_name)
        val tvCheck: TextView = itemView.findViewById(R.id.tv_tile_check)
        var boundKey: String = ""
    }
}
