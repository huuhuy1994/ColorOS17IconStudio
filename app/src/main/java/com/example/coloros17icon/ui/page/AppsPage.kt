package com.example.coloros17icon.ui.page

import com.example.coloros17icon.ui.widget.GridGlass
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.GridLayoutManager
import com.example.coloros17icon.core.apps.AppFilterGroup
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.pack.IconCatalog
import com.example.coloros17icon.databinding.HeaderAppsBinding
import com.example.coloros17icon.databinding.PageListBinding
import com.example.coloros17icon.ui.AppsStore
import com.example.coloros17icon.ui.MainActivity
import com.example.coloros17icon.ui.adapter.AppGridAdapter
import com.example.coloros17icon.ui.adapter.GridItem
import com.example.coloros17icon.ui.widget.Chips

/** Mọi ứng dụng trên máy với icon đúng như sẽ xuất ra; giữ để chọn nhiều. */
class AppsPage(private val host: MainActivity, parent: ViewGroup) : Page {

    private val list = PageListBinding.inflate(LayoutInflater.from(host), parent, false).root
    private val head = HeaderAppsBinding.inflate(LayoutInflater.from(host), parent, false)
    private val catalog = IconCatalog.get(host)
    private var group = AppFilterGroup.ALL
    private var byKey: Map<String, InstalledAppItem> = emptyMap()
    private val adapter = AppGridAdapter(head.root,
        onClick = { item -> byKey[item.key]?.let { host.openInStudio(it) } },
        onSelection = { host.showBatchBar(it.size) })
    override val root: View get() = list

    init {
        list.layoutManager = GridLayoutManager(host, 4).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = adapter.spanOf(position, 4)
            }
        }
        list.adapter = adapter
        list.addItemDecoration(GridGlass(4, 1))
        head.subtitle.text = "Đang đọc danh sách ứng dụng…"
        head.search.addTextChangedListener { filter() }
        Chips<AppFilterGroup>(head.chips) { group = it; filter() }.setup(AppFilterGroup.entries, AppFilterGroup.ALL) { it.label }
    }

    private fun filter() {
        val q = InstalledAppsRepository.fold(head.search.text?.toString().orEmpty().trim())
        val custom = host.prefs.getAllPerAppOverrides().keys
        val shown = AppsStore.apps.filter { app ->
            InstalledAppsRepository.matchesFilter(app, group, custom) { catalog.find(it.packageName, it.activityName) != null } &&
                InstalledAppsRepository.matchesQuery(app, q)
        }
        adapter.submit(shown.map { app -> GridItem(app.key, app.label) { AppIconPipeline.render(host, app, host.prefs, 192) } })
        head.empty.visibility = if (shown.isEmpty() && AppsStore.apps.isNotEmpty()) View.VISIBLE else View.GONE
        head.empty.text = when {
            q.isNotEmpty() -> "Không có ứng dụng nào khớp “${head.search.text}”."
            group == AppFilterGroup.UNCOVERED -> "Mọi ứng dụng trên máy đều đã có icon vẽ sẵn."
            group == AppFilterGroup.CUSTOMIZED -> "Chưa tùy chỉnh ứng dụng nào. Chạm một icon để bắt đầu."
            else -> "Không có ứng dụng nào trong nhóm này."
        }
    }

    override fun onAppsChanged() {
        byKey = AppsStore.apps.associateBy { it.key }
        head.subtitle.text = "${AppsStore.apps.size} ứng dụng. Chạm để chỉnh, giữ để chọn nhiều."
        filter()
    }

    override fun onStyleChanged() {
        adapter.invalidateIcons()
        if (group == AppFilterGroup.CUSTOMIZED) filter()
    }

    val selectedApps: List<InstalledAppItem> get() = adapter.selection.mapNotNull { byKey[it] }
    fun selectAll() = adapter.selectAll()
    fun clearSelection() = adapter.clearSelection()

    override fun onBack(): Boolean {
        if (!adapter.selecting) return false
        adapter.clearSelection()
        return true
    }

    override fun scrollToTop() = list.smoothScrollToPosition(0)
    override fun setInsets(top: Int, bottom: Int) = list.setPadding(list.paddingLeft, top, list.paddingRight, bottom)
    override fun release() = adapter.release()
}
