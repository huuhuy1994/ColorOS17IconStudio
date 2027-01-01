package com.example.coloros17icon.ui.page

import android.view.View

interface Page {
    val root: View
    fun setInsets(top: Int, bottom: Int)
    /** Trang vừa được mở. */
    fun refresh() {}
    fun onAppsChanged() {}
    /** Kiểu kính, tùy chỉnh ứng dụng hoặc màu nhấn vừa đổi. */
    fun onStyleChanged() {}
    fun scrollToTop() {}
    fun onKeyboardHidden() {}
    /** Trả về true nếu trang tự xử lý nút quay lại. */
    fun onBack(): Boolean = false
    fun release() {}
}
