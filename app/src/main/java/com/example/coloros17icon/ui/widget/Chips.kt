package com.example.coloros17icon.ui.widget

import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.coloros17icon.R

/** Hàng viên chọn một: dựng một lần, sau đó chỉ đổi trạng thái chọn. */
class Chips<T>(private val row: LinearLayout, private val onPick: (T) -> Unit) {
    private val views = ArrayList<Pair<T, TextView>>()

    fun setup(items: List<T>, selected: T?, label: (T) -> String) {
        row.removeAllViews()
        views.clear()
        val d = row.resources.displayMetrics.density
        items.forEachIndexed { i, item ->
            val chip = TextView(row.context).apply {
                text = label(item)
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(ContextCompat.getColorStateList(context, R.color.chip_text))
                setBackgroundResource(R.drawable.bg_chip)
                minHeight = (38 * d).toInt()
                setPadding((15 * d).toInt(), 0, (15 * d).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (38 * d).toInt()).apply { if (i > 0) marginStart = (8 * d).toInt() }
                isClickable = true
                isFocusable = true
                setOnClickListener { select(item); onPick(item) }
            }
            Squish.attach(chip)
            views += item to chip
            row.addView(chip)
        }
        select(selected)
    }

    fun select(item: T?) = views.forEach { (v, chip) -> chip.isSelected = v == item }
}
