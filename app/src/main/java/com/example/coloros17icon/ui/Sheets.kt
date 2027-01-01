package com.example.coloros17icon.ui

import android.content.Context
import com.example.coloros17icon.ui.widget.LiquidScene
import com.example.coloros17icon.ui.widget.GridGlass
import com.example.coloros17icon.ui.widget.AuroraDrawable
import androidx.core.content.ContextCompat
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.EditText
import android.view.Gravity
import android.text.TextUtils
import android.graphics.Typeface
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

    private fun dp(c: Context, v: Float) = (v * c.resources.displayMetrics.density).toInt()

    /** Tấm kính nổi cách mép màn hình 12dp. Nền trời của ứng dụng nằm ngay trong tấm nên kính bên trong vẫn bẻ cong được. */
    private fun dialog(context: Context, view: View, heightPx: Int = ViewGroup.LayoutParams.WRAP_CONTENT): BottomSheetDialog = BottomSheetDialog(context).apply {
        val pane = FrameLayout(context).apply {
            background = ContextCompat.getDrawable(context, R.drawable.bg_sheet)
            addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        LiquidScene.attach(pane, AuroraDrawable.scene(context), paintBackground = false)
        val frame = FrameLayout(context).apply {
            setPadding(dp(context, 12f), dp(context, 12f), dp(context, 12f), dp(context, 12f))
            clipToPadding = false
            addView(pane, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        setContentView(frame, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx))
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        padBottom(frame)
        fixOldNavigationBar()
        setOnShowListener { LiquidBehind.blur(this) }
    }

    /** Thanh việc ở đáy bảng: nút đóng và việc chính. */
    private fun bar(context: Context, label: String, icon: Int, danger: Boolean, onClose: () -> Unit, onGo: () -> Unit): LinearLayout = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundResource(R.drawable.bg_bar)
        val p = dp(context, 6f); setPadding(p, p, p, p)
        addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_close); setColorFilter(context.getColor(R.color.text_primary))
            scaleType = ImageView.ScaleType.CENTER; contentDescription = "Đóng"
            setOnClickListener { onClose() }; Squish.attach(this, 0.9f)
        }, LinearLayout.LayoutParams(dp(context, 54f), dp(context, 52f)))
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER
            setBackgroundResource(if (danger) R.drawable.bg_btn_danger else R.drawable.bg_btn_accent)
            contentDescription = label; isClickable = true; isFocusable = true
            if (icon != 0) addView(ImageView(context).apply { setImageResource(icon); setColorFilter(context.getColor(R.color.on_accent)) },
                LinearLayout.LayoutParams(dp(context, 21f), dp(context, 21f)).apply { marginEnd = dp(context, 9f) })
            addView(TextView(context, null, 0, R.style.Text_Title).apply { text = label; setTextColor(context.getColor(R.color.on_accent)); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            setOnClickListener { onGo() }; Squish.attach(this, 0.97f)
        }, LinearLayout.LayoutParams(0, dp(context, 52f), 1f))
    }

    private fun page(context: Context, title: String, note: String?): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(context, 14f), dp(context, 22f), dp(context, 14f), dp(context, 12f))
        addView(TextView(context, null, 0, R.style.Text_Large).apply { text = title; textSize = 24f; setPadding(dp(context, 8f), 0, dp(context, 8f), 0) })
        if (!note.isNullOrBlank()) addView(TextView(context, null, 0, R.style.Text_Note).apply { text = note; textSize = 14f; setPadding(dp(context, 8f), dp(context, 5f), dp(context, 8f), 0) })
    }

    private fun wide(context: Context, top: Float) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(context, top) }

    /** Các bước đánh số trong một tấm kính. */
    private fun stepCard(context: Context, steps: List<String>): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.bg_card)
        setPadding(dp(context, 16f), dp(context, 3f), dp(context, 16f), dp(context, 3f))
        steps.forEachIndexed { i, s ->
            if (i > 0) addView(View(context).apply { setBackgroundColor(context.getColor(R.color.track)) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { marginStart = dp(context, 34f) })
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(context, 58f)
                addView(TextView(context).apply { text = "${i + 1}"; textSize = 26f; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); setTextColor(context.getColor(R.color.accent)) },
                    LinearLayout.LayoutParams(dp(context, 34f), ViewGroup.LayoutParams.WRAP_CONTENT))
                addView(TextView(context, null, 0, R.style.Text_Title).apply { text = s; textSize = 15.5f; setPadding(0, dp(context, 10f), 0, dp(context, 10f)) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            })
        }
    }

    /** Hỏi một việc, kèm các bước nếu cần làm tay. */
    fun ask(context: Context, title: String, note: String, go: String, icon: Int = R.drawable.ic_apply, steps: List<String> = emptyList(), danger: Boolean = false, onGo: () -> Unit) {
        val v = page(context, title, note)
        lateinit var sheet: BottomSheetDialog
        if (steps.isNotEmpty()) v.addView(stepCard(context, steps), wide(context, 14f))
        v.addView(bar(context, go, icon, danger, { sheet.dismiss() }) { sheet.dismiss(); onGo() }, wide(context, 16f))
        sheet = dialog(context, v)
        sheet.show()
    }

    /** Chọn một mục trong vài mục. */
    fun choose(context: Context, title: String, items: List<Pair<String, String>>, current: Int, onPick: (Int) -> Unit) {
        val v = page(context, title, null)
        lateinit var sheet: BottomSheetDialog
        var at = current
        val rows = ArrayList<View>()
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundResource(R.drawable.bg_card)
            val p = dp(context, 6f); setPadding(p, p, p, p)
            items.forEachIndexed { i, (name, note) ->
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(context, 58f)
                    setBackgroundResource(R.drawable.bg_preset); setPadding(dp(context, 18f), dp(context, 8f), dp(context, 18f), dp(context, 8f))
                    isSelected = i == at; isClickable = true; isFocusable = true; contentDescription = name
                    addView(TextView(context, null, 0, R.style.Text_Title).apply { text = name; textSize = 16f })
                    if (note.isNotBlank()) addView(TextView(context, null, 0, R.style.Text_Note).apply { text = note })
                    setOnClickListener { at = i; rows.forEachIndexed { k, r -> r.isSelected = k == i } }
                    rows += this
                }, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
        }
        v.addView(androidx.core.widget.NestedScrollView(context).apply { addView(card); isVerticalScrollBarEnabled = false }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { topMargin = dp(context, 14f) })
        v.addView(bar(context, "Dùng kiểu này", R.drawable.ic_apply, false, { sheet.dismiss() }) { sheet.dismiss(); if (at >= 0) onPick(at) }, wide(context, 14f))
        sheet = dialog(context, v)
        sheet.show()
    }

    /** Hỏi một dòng chữ. */
    fun input(context: Context, title: String, hint: String, go: String, onText: (String) -> Unit) {
        val v = page(context, title, null)
        lateinit var sheet: BottomSheetDialog
        val field = EditText(context, null, 0, R.style.Field).apply { this.hint = hint; setSingleLine() }
        v.addView(field, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 54f)).apply { topMargin = dp(context, 14f) })
        v.addView(bar(context, go, R.drawable.ic_apply, false, { sheet.dismiss() }) { sheet.dismiss(); onText(field.text.toString()) }, wide(context, 14f))
        sheet = dialog(context, v)
        sheet.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        sheet.show()
        field.requestFocus()
    }

    /** Icon đang dùng đặt cạnh icon của bộ này. */
    fun compare(host: MainActivity) {
        val v = page(host, "Trước và sau", null)
        lateinit var sheet: BottomSheetDialog
        val card = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setBackgroundResource(R.drawable.bg_card); setPadding(0, dp(host, 6f), 0, dp(host, 6f)) }
        v.addView(card, wide(host, 14f))
        v.addView(LinearLayout(host).apply {
            listOf("Đang dùng" to R.color.text_secondary, "Icon Studio" to R.color.accent).forEach { (t, c) ->
                addView(TextView(host, null, 0, R.style.Text_Note).apply { text = t; gravity = Gravity.CENTER; textSize = 14f; setTextColor(host.getColor(c)) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
        }, wide(host, 9f))
        v.addView(bar(host, "Áp dụng gói", R.drawable.ic_apply, false, { sheet.dismiss() }) { sheet.dismiss(); apply(host) }, wide(host, 14f))
        sheet = dialog(host, v)
        host.homeTiles(withOriginals = true) { tiles ->
            card.removeAllViews()
            tiles.takeLast(4).forEachIndexed { i, t ->
                if (i > 0) card.addView(View(host).apply { setBackgroundColor(host.getColor(R.color.track)) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { marginStart = dp(host, 16f); marginEnd = dp(host, 16f) })
                card.addView(LinearLayout(host).apply {
                    gravity = Gravity.CENTER; contentDescription = t.label
                    listOf(t.original, t.glass).forEach { bmp ->
                        addView(FrameLayout(host).apply { addView(ImageView(host).apply { setImageBitmap(bmp) }, FrameLayout.LayoutParams(dp(host, 62f), dp(host, 62f), Gravity.CENTER)) }, LinearLayout.LayoutParams(0, dp(host, 82f), 1f))
                    }
                })
            }
            if (!sheet.isShowing && !host.isFinishing) sheet.show()
        }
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
                    "Nhấn giữ màn hình chính, chọn Hình nền và kiểu",
                    "Vuốt hết sang phải tới Biểu tượng",
                    "Chọn “$name” rồi áp dụng")
                LauncherApply.Kind.MANUAL -> listOf(
                    "Mở cài đặt launcher, vào Biểu tượng hoặc Gói icon",
                    "Chọn “$name”")
            }
            if (list.isNotEmpty()) b.steps.addView(stepCard(context, list))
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
        b.go.addView(bar(context, if (target.kind == LauncherApply.Kind.DIRECT) "Áp dụng" else "Về màn hình chính",
            if (target.kind == LauncherApply.Kind.DIRECT) R.drawable.ic_apply else R.drawable.ic_g_home, false, { sheet.dismiss() }) {
            sheet.dismiss()
            if (target.kind != LauncherApply.Kind.DIRECT || !LauncherApply.apply(context, target, chosen)) LauncherApply.goHome(context)
        }, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        sheet.show()
    }

    /** Chọn một hoặc nhiều ứng dụng. */
    fun pickApps(context: Context, title: String, prefs: IconStudioPrefs, max: Int, initial: List<String> = emptyList(), onPicked: (List<InstalledAppItem>) -> Unit) {
        val b = SheetAppListBinding.inflate(LayoutInflater.from(context))
        val sheet = dialog(context, b.root, (context.resources.displayMetrics.heightPixels * 0.86f).toInt())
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
        b.list.addItemDecoration(GridGlass(4, 0))
        fun filter(q: String) = adapter.submit(apps.filter { InstalledAppsRepository.matchesQuery(it, InstalledAppsRepository.fold(q.trim())) }
            .map { a -> GridItem(a.key, a.label) { AppIconPipeline.render(context, a, prefs, 192) } })
        filter("")
        b.search.addTextChangedListener { filter(it?.toString().orEmpty()) }
        if (max > 1) {
            b.done.visibility = View.VISIBLE
            adapter.startSelecting(initial.filter { it in byKey })
            b.done.setOnClickListener { sheet.dismiss(); onPicked(adapter.selection.mapNotNull { byKey[it] }) }
        }
        sheet.setOnDismissListener { adapter.release() }
        sheet.show()
    }
}
