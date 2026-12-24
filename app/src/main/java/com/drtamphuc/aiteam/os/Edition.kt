package com.drtamphuc.aiteam.os

import android.content.Context
import com.drtamphuc.aiteam.WidgetApiClient

/**
 * Bản chuẩn (cho người dùng ngoài) và bản đã ghép máy chủ riêng của chủ.
 * Chưa ghép máy chủ nào thì là bản chuẩn: mọi tính năng chạy trên máy; việc cần AI hoặc máy chủ hiện rõ "cần kết nối".
 */
object Edition {
    @JvmStatic fun chuan(c: Context): Boolean = !WidgetApiClient.canCall(c.applicationContext)

    /** APK công khai: không có dịch vụ Trợ năng và Đọc thông báo, nên ẩn mọi nút xin hai quyền đó. */
    @JvmStatic
    fun congKhai(c: Context): Boolean = c.resources.getBoolean(com.drtamphuc.aiteam.R.bool.paos_cong_khai)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_gioi_thieu", Context.MODE_PRIVATE)
    fun daXemGioiThieu(c: Context) = prefs(c).getBoolean("xong", false)
    fun datDaXem(c: Context, v: Boolean = true) = prefs(c).edit().putBoolean("xong", v).apply()
    fun daAnThe(c: Context) = prefs(c).getBoolean("an_the", false)
    fun anThe(c: Context, v: Boolean = true) = prefs(c).edit().putBoolean("an_the", v).apply()

    /** Tên PAOS gọi người dùng: tên tự đặt → tên tài khoản PAOS → không tên. Không gắn sẵn tên ai trong app. */
    @JvmStatic fun tenGoi(c: Context): String =
        prefs(c).getString("ten_goi", "").orEmpty().trim().ifEmpty {
            com.drtamphuc.aiteam.os.congdong.CongDong.nguoi(c)?.ten.orEmpty().trim()
        }
    fun datTenGoi(c: Context, ten: String) = prefs(c).edit().putString("ten_goi", ten.trim().take(40)).apply()
    fun tenTuDat(c: Context): String = prefs(c).getString("ten_goi", "").orEmpty()

    /** Đại từ gọi người dùng trong câu: chủ máy chủ là "sếp", người dùng ngoài là "bạn". */
    @JvmStatic fun xung(c: Context): String = if (chuan(c)) "bạn" else "sếp"
    @JvmStatic fun Xung(c: Context): String = xung(c).replaceFirstChar { it.uppercase() }

    /** "Chào buổi sáng, Lan" / "Chào buổi sáng". */
    @JvmStatic fun loiChao(c: Context, gio: Int): String {
        val buoi = when { gio < 4 -> "Khuya rồi"; gio < 11 -> "Chào buổi sáng"; gio < 13 -> "Chào buổi trưa"; gio < 18 -> "Chào buổi chiều"; else -> "Chào buổi tối" }
        val ten = tenGoi(c)
        return if (ten.isEmpty()) buoi else "$buoi, $ten"
    }
}
