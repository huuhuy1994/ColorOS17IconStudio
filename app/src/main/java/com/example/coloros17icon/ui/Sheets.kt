package com.example.coloros17icon.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.GridLayoutManager
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apply.LauncherApply
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.pack.PersonalPackBuilder
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.databinding.SheetAppListBinding
import com.example.coloros17icon.databinding.SheetApplyBinding
import com.example.coloros17icon.databinding.SheetIconBinding
import com.example.coloros17icon.ui.adapter.AppGridAdapter
import com.example.coloros17icon.ui.adapter.GridItem
import com.example.coloros17icon.ui.widget.LiquidBehind
import com.example.coloros17icon.ui.widget.Squish
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog

/** Các bảng trượt từ dưới lên. */
object Sheets {

    private fun dialog(context: Context, view: View): BottomSheetDialog = BottomSheetDialog(context).apply {
        setContentView(view)
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        padBottom(view)
        fixOldNavigationBar()
        setOnShowListener { LiquidBehind.blur(this) }
    }

    /** Android 8.0 không đổi được nút điều hướng sang màu tối nên cần nền sẫm phía sau. */
    @Suppress("DEPRECATION")
    private fun BottomSheetDialog.fixOldNavigationBar() {
        if (Build.VERSION.SDK_INT < 27) window?.navigationBarColor = 0x66000000
    }

    private fun padBottom(view: View) {
        val base = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, i ->
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight,
                base + maxOf(i.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom, i.getInsets(WindowInsetsCompat.Type.ime()).bottom))
            i
        }
    }

    fun icon(context: Context, bitmap: Bitmap?, title: String, note: String, primary: String, onPrimary: () -> Unit, secondary: String, onSecondary: () -> Unit) {
        val b = SheetIconBinding.inflate(LayoutInflater.from(context))
        val sheet = dialog(context, b.root)
        b.icon.setImageBitmap(bitmap)
        b.title.text = title
        b.note.text = note
        b.primary.text = primary
        b.secondary.text = secondary
        Squish.attach(b.primary)
        Squish.attach(b.secondary)
        b.primary.setOnClickListener { sheet.dismiss(); onPrimary() }
        b.secondary.setOnClickListener { sheet.dismiss(); onSecondary() }
        sheet.show()
    }

    /** Chọn gói (gói có sẵn hoặc gói cá nhân) rồi áp dụng theo launcher đang dùng. */
    fun apply(context: Context) {
        val b = SheetApplyBinding.inflate(LayoutInflater.from(context))
        val sheet = dialog(context, b.root)
        val target = LauncherApply.current(context)
        val personal = PersonalPackBuilder.isInstalled(context)
        val own = context.getString(R.string.app_name)
        var chosen = if (personal) PersonalPackBuilder.PACKAGE else context.packageName

        fun steps() {
            val name = if (chosen == PersonalPackBuilder.PACKAGE) "ColorOS 17 · Máy của tôi" else own
            b.steps.removeAllViews()
            val list = when (target.kind) {
                LauncherApply.Kind.DIRECT -> emptyList()
                LauncherApply.Kind.COLOROS -> listOf(
                    "Nhấn giữ vùng trống trên màn hình chính, chọn Hình nền và kiểu.",
                    "Vuốt hết sang phải tới mục Biểu tượng.",
                    "Chọn “$name” rồi áp dụng.")
                LauncherApply.Kind.MANUAL -> listOf(
                    "Mở cài đặt của launcher, tìm mục Biểu tượng hoặc Gói icon.",
                    "Chọn “$name”.")
            }
            list.forEachIndexed { i, s ->
                b.steps.addView(TextView(context, null, 0, R.style.Text_Body).apply {
                    text = "${i + 1}.  $s"
                    setPadding(0, (10 * resources.displayMetrics.density).toInt(), 0, 0)
                })
            }
        }

        b.note.text = when (target.kind) {
            LauncherApply.Kind.DIRECT -> "Gửi thẳng gói icon sang ${target.name}."
            LauncherApply.Kind.COLOROS -> "ColorOS chọn gói icon ngay trên màn hình chính:"
            LauncherApply.Kind.MANUAL -> "Launcher này không nhận lệnh áp dụng tự động, làm theo các bước sau:"
        }
        if (personal) {
            val d = context.resources.displayMetrics.density
            listOf(PersonalPackBuilder.PACKAGE to "Gói của máy này (mọi ứng dụng)", context.packageName to "Gói vẽ sẵn").forEach { (pkg, label) ->
                b.choices.addView(TextView(context, null, 0, R.style.Text_Body).apply {
                    text = label
                    tag = pkg
                    setBackgroundResource(R.drawable.bg_preset)
                    isSelected = pkg == chosen
                    setPadding((18 * d).toInt(), (15 * d).toInt(), (18 * d).toInt(), (15 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (8 * d).toInt() }
                    setOnClickListener {
                        chosen = pkg
                        for (i in 0 until b.choices.childCount) b.choices.getChildAt(i).let { v -> v.isSelected = v.tag == pkg }
                        steps()
                    }
                })
            }
        }
        steps()
        b.go.text = if (target.kind == LauncherApply.Kind.DIRECT) "Áp dụng" else "Về màn hình chính"
        Squish.attach(b.go)
        b.go.setOnClickListener {
            sheet.dismiss()
            if (target.kind != LauncherApply.Kind.DIRECT || !LauncherApply.apply(context, target, chosen)) LauncherApply.goHome(context)
        }
        sheet.show()
    }

    /** Chọn một hoặc nhiều ứng dụng. */
    fun pickApps(context: Context, title: String, prefs: IconStudioPrefs, max: Int, initial: List<String> = emptyList(), onPicked: (List<InstalledAppItem>) -> Unit) {
        val b = SheetAppListBinding.inflate(LayoutInflater.from(context))
        val sheet = BottomSheetDialog(context)
        b.title.text = title
        val apps = AppsStore.apps
        val byKey = apps.associateBy { it.key }
        lateinit var adapter: AppGridAdapter
        fun label(n: Int) { b.done.text = if (n == 0) "Chọn tối đa $max ứng dụng" else "Dùng $n ứng dụng" }
        adapter = AppGridAdapter(null, onClick = { item ->
            byKey[item.key]?.let { sheet.dismiss(); onPicked(listOf(it)) }
        }, onSelection = if (max > 1) { s -> label(s.size) } else null, maxSelection = max)
        b.list.layoutManager = GridLayoutManager(context, 4)
        b.list.adapter = adapter
        fun filter(q: String) = adapter.submit(apps.filter { InstalledAppsRepository.matchesQuery(it, InstalledAppsRepository.fold(q.trim())) }
            .map { a -> GridItem(a.key, a.label) { AppIconPipeline.render(context, a, prefs, 192) } })
        filter("")
        b.search.addTextChangedListener { filter(it?.toString().orEmpty()) }
        if (max > 1) {
            b.done.visibility = View.VISIBLE
            adapter.startSelecting(initial.filter { it in byKey })
            b.done.setOnClickListener { sheet.dismiss(); onPicked(adapter.selection.mapNotNull { byKey[it] }) }
        }
        sheet.setContentView(b.root)
        b.root.layoutParams = b.root.layoutParams.apply { height = (context.resources.displayMetrics.heightPixels * 0.86f).toInt() }
        padBottom(b.root)
        sheet.fixOldNavigationBar()
        sheet.behavior.skipCollapsed = true
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.setOnDismissListener { adapter.release() }
        sheet.show()
    }
}
