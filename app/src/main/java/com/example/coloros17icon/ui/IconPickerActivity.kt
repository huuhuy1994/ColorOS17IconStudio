package com.example.coloros17icon.ui

import com.example.coloros17icon.ui.widget.AuroraDrawable
import com.example.coloros17icon.ui.widget.GridGlass
import com.example.coloros17icon.ui.widget.LiquidScene
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.GridLayoutManager
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.pack.IconCatalog
import com.example.coloros17icon.databinding.ActivityWidgetConfigBinding
import com.example.coloros17icon.ui.adapter.AppGridAdapter
import com.example.coloros17icon.ui.adapter.GridItem

/** Launcher gọi màn này khi người dùng đổi icon của một ứng dụng; trả về ảnh và mã tài nguyên của icon được chọn. */
class IconPickerActivity : AppCompatActivity() {

    private lateinit var adapter: AppGridAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val b = ActivityWidgetConfigBinding.inflate(layoutInflater)
        setContentView(b.root)
        LiquidScene.attach(b.root, AuroraDrawable.scene(this))
        padForBars(b.root)
        b.title.text = "Chọn một icon"
        b.showLabel.visibility = View.GONE
        val catalog = IconCatalog.get(this)
        adapter = AppGridAdapter(null, onClick = { item -> catalog.byKey[item.key]?.let(::deliver) })
        b.list.layoutManager = GridLayoutManager(this, 4)
        b.list.adapter = adapter
        b.list.addItemDecoration(GridGlass(4, 0))
        fun filter(q: String) {
            val f = InstalledAppsRepository.fold(q.trim())
            adapter.submit(catalog.entries.filter { f.isEmpty() || f in InstalledAppsRepository.fold(it.label) || f in it.key }
                .map { e -> GridItem(e.key, e.label) { IconCatalog.bitmap(this, e.drawableName) } })
        }
        filter("")
        b.search.addTextChangedListener { filter(it?.toString().orEmpty()) }
    }

    private fun deliver(entry: IconCatalog.Entry) {
        val id = IconCatalog.drawableId(this, entry.drawableName)
        val bmp: Bitmap = IconCatalog.bitmap(this, entry.drawableName) ?: return
        val ref = Intent.ShortcutIconResource().apply { packageName = this@IconPickerActivity.packageName; resourceName = resources.getResourceName(id) }
        @Suppress("DEPRECATION")
        setResult(RESULT_OK, Intent().putExtra("icon", bmp).putExtra(Intent.EXTRA_SHORTCUT_ICON, bmp).putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, ref))
        finish()
    }

    override fun onDestroy() {
        adapter.release()
        super.onDestroy()
    }
}

internal fun padForBars(root: View) {
    val left = root.paddingLeft
    val right = root.paddingRight
    ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
        val bars = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
        v.setPadding(left + bars.left, bars.top, right + bars.right, bars.bottom)
        i
    }
}
