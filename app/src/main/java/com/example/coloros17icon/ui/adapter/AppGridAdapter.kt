package com.example.coloros17icon.ui.adapter

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.coloros17icon.R
import com.example.coloros17icon.databinding.ItemAppTileBinding
import com.example.coloros17icon.ui.widget.Squish
import java.util.concurrent.Executors

/** Một ô trong lưới icon. [render] chạy ở luồng nền. */
class GridItem(val key: String, val label: String, val render: () -> Bitmap?)

/**
 * Lưới icon dùng chung cho Bộ icon, Ứng dụng, màn chọn và cấu hình widget.
 * Phần đầu trang (tiêu đề, tìm kiếm) là một view có sẵn, không bị dựng lại khi lọc nên không mất tiêu điểm bàn phím.
 */
class AppGridAdapter(
    private val header: View?,
    private val onClick: (GridItem) -> Unit,
    private val onSelection: ((Set<String>) -> Unit)? = null,
    private val maxSelection: Int = Int.MAX_VALUE
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: List<GridItem> = emptyList()
    private val selected = LinkedHashSet<String>()
    private var epoch = 0
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newFixedThreadPool(2)
    private val cache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    var selecting = false
        private set
    val selection: List<String> get() = selected.toList()
    private val offset get() = if (header == null) 0 else 1

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        recyclerView.itemAnimator = null
    }

    fun submit(list: List<GridItem>) {
        // Không dùng notifyDataSetChanged: đầu trang chứa ô tìm kiếm sẽ bị gỡ ra và mất bàn phím.
        val old = items.size
        items = list
        val shared = minOf(old, list.size)
        if (shared > 0) notifyItemRangeChanged(offset, shared)
        if (list.size > old) notifyItemRangeInserted(offset + old, list.size - old)
        else if (old > list.size) notifyItemRangeRemoved(offset + list.size, old - list.size)
    }

    /** Vẽ lại toàn bộ sau khi đổi kiểu kính. */
    fun invalidateIcons() {
        epoch++
        cache.evictAll()
        notifyItemRangeChanged(offset, items.size)
    }

    fun startSelecting(initial: Collection<String> = emptyList()) {
        selecting = true
        selected.clear()
        selected.addAll(initial)
        changed()
    }

    fun selectAll() {
        selecting = true
        selected.addAll(items.map { it.key })
        changed()
    }

    fun clearSelection() {
        if (!selecting && selected.isEmpty()) return
        selecting = false
        selected.clear()
        changed()
    }

    private fun changed() {
        notifyItemRangeChanged(offset, items.size)
        onSelection?.invoke(selected)
    }

    fun release() { pool.shutdownNow() }

    fun spanOf(position: Int, columns: Int): Int = if (header != null && position == 0) columns else 1

    override fun getItemCount() = items.size + offset
    override fun getItemViewType(position: Int) = if (header != null && position == 0) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        if (viewType == 0) {
            (header!!.parent as? ViewGroup)?.removeView(header)
            header.layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            return object : RecyclerView.ViewHolder(header) {}
        }
        return TileHolder(ItemAppTileBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is TileHolder) holder.bind(items[position - offset])
    }

    inner class TileHolder(private val b: ItemAppTileBinding) : RecyclerView.ViewHolder(b.root) {
        @Volatile private var bound = ""

        init {
            Squish.attach(b.root, 0.92f)
        }

        fun bind(item: GridItem) {
            val cacheKey = "$epoch|${item.key}"
            bound = cacheKey
            b.name.text = item.label
            val on = item.key in selected
            b.check.visibility = if (selecting) View.VISIBLE else View.GONE
            b.check.isSelected = on
            b.check.setImageResource(if (on) R.drawable.ic_apply else 0)
            b.root.contentDescription = if (selecting) "${item.label}, ${if (on) "đã chọn" else "chưa chọn"}" else item.label
            b.root.setOnClickListener { if (selecting) toggle(item) else onClick(item) }
            b.root.setOnLongClickListener {
                if (onSelection == null) return@setOnLongClickListener false
                if (!selecting) { selecting = true; selected.add(item.key); changed() } else toggle(item)
                true
            }
            val ready = cache.get(cacheKey)
            b.icon.setImageBitmap(ready)
            if (ready != null || pool.isShutdown) return
            pool.execute {
                // Ô đã cuộn qua thì bỏ, không dựng thừa.
                if (bound != cacheKey) return@execute
                val bmp = runCatching { item.render() }.getOrNull() ?: return@execute
                cache.put(cacheKey, bmp)
                main.post { if (bound == cacheKey) b.icon.setImageBitmap(bmp) }
            }
        }

        private fun toggle(item: GridItem) {
            if (!selected.remove(item.key)) {
                if (selected.size >= maxSelection) return
                selected.add(item.key)
            }
            if (selected.isEmpty() && maxSelection == Int.MAX_VALUE) { clearSelection(); return }
            bindingAdapterPosition.let { if (it != RecyclerView.NO_POSITION) notifyItemChanged(it) }
            onSelection?.invoke(selected)
        }
    }
}
