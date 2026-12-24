package com.drtamphuc.aiteam.os.congdong

import android.app.ActivityManager
import android.content.Context
import com.drtamphuc.aiteam.os.brain.HatNao
import com.drtamphuc.aiteam.os.brain.PaosKho
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Tự nhận bản cập nhật Kho tri thức Y khoa (gói .paos) phát hành từ máy chủ.
 * Mỗi phiên bản chỉ nạp một lần: người dùng gỡ gói thì không tự nạp lại cho đến khi có bản mới.
 */
object KhoCapNhat {
    data class Goi(val id: String, val ten: String, val phienBan: String, val sha256: String)

    /** Các gói trong danh mục mà máy chưa từng nhận đúng phiên bản đó. Thuần Kotlin để kiểm thử. */
    fun canTai(danhMuc: JSONObject, daNhan: Map<String, String>): List<Goi> {
        val a = danhMuc.optJSONArray("goi") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            .map { Goi(it.optString("id"), it.optString("ten"), it.optString("phienBan"), it.optString("sha256")) }
            .filter { it.id.matches(Regex("[a-z0-9-]{1,48}")) && it.phienBan.isNotBlank() && daNhan[it.id] != it.phienBan }
    }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Gọi từ luồng nền. Sai mã băm hoặc tải lỗi thì bỏ qua, lần đồng bộ sau thử lại. */
    @Synchronized
    fun kiemTra(c: Context) {
        val app = c.applicationContext
        val danhMuc = CongDong.khoDanhMuc(app) ?: return
        val p = app.getSharedPreferences("paos_kho_cap_nhat", Context.MODE_PRIVATE)
        val daNhan = p.all.mapValues { it.value.toString() }
        val can = canTai(danhMuc, daNhan)
        if (can.isEmpty()) return
        val ram = (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).let { am -> ActivityManager.MemoryInfo().also(am::getMemoryInfo).totalMem }
        val xong = can.filter { g ->
            val b = CongDong.khoTai(app, g.id) ?: return@filter false
            if (!sha(b).equals(g.sha256, ignoreCase = true)) return@filter false
            PaosKho.nap(app, b, HatNao.capMay(ram).hat)
            val ok = PaosKho.danhSach(app).any { it.id == g.id && it.phienBan == g.phienBan }
            if (ok) p.edit().putString(g.id, g.phienBan).apply()
            ok
        }
        if (xong.isNotEmpty()) CongDong.baoTin(app, "Đã cập nhật Kho tri thức Y khoa", xong.joinToString("\n") { it.ten })
    }
}
