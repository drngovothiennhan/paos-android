package com.drtamphuc.aiteam.os.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * Chấm báo tin trên biểu tượng: ứng dụng nào còn thông báo chưa xem. Chỉ giữ trong bộ nhớ, không lưu nội dung.
 * PAOS tự ẩn thông báo gốc (chế độ gom) thì chấm vẫn còn; người dùng xem, gạt đi hoặc mở ứng dụng thì hết.
 */
object ChamTin {
    private val khoa = HashMap<String, String>() // khoá thông báo → gói
    var goi by mutableStateOf<Set<String>>(emptySet()); private set

    @JvmStatic fun den(k: String?, pkg: String?, tinhTin: Boolean) {
        if (k == null || pkg.isNullOrEmpty() || !tinhTin) return
        synchronized(khoa) { khoa[k] = pkg; tinh() }
    }
    /** [tuAn]: PAOS tự ẩn bản gốc, không phải người dùng đã xem. */
    @JvmStatic fun di(k: String?, tuAn: Boolean) { if (k != null && !tuAn) synchronized(khoa) { if (khoa.remove(k) != null) tinh() } }
    fun daMo(pkg: String) = synchronized(khoa) { if (khoa.values.removeAll { it == pkg }) tinh() }
    private fun tinh() { val s = khoa.values.toSet(); if (s != goi) goi = s }
}

/** Chỗ đứng của từng biểu tượng, để ứng dụng bung ra đúng từ biểu tượng vừa chạm. Chỉ giữ tham chiếu, không tính gì khi cuộn. */
object ChoHinh {
    private val o = HashMap<String, LayoutCoordinates>()
    fun ghi(k: String, c: LayoutCoordinates) { o[k] = c }
    fun cua(k: String): LayoutCoordinates? = o[k]?.takeIf { it.isAttached } ?: run { o.remove(k); null }
}
