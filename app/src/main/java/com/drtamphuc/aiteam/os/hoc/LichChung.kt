package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import com.drtamphuc.aiteam.os.data.Api
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Buổi học dùng chung giữa các máy cùng nối một AI Team: máy đọc được lịch trường gửi lên, máy khác nhận về, nên máy nào cũng thấy đúng phòng. */
object LichChung {
    private fun so(c: Context) = c.applicationContext.getSharedPreferences("paos_lich_chung", Context.MODE_PRIVATE)
    internal fun ma(ds: List<LichTruong.Muc>) = JSONArray().apply { ds.forEach { put(JSONObject().put("d", it.ngay.toString()).put("b", it.bd).put("k", it.kt).put("m", it.mon).put("n", it.noi).put("t", it.thi).put("h", it.ma).put("x", it.nghi).put("o", it.truc).put("l", it.link)) } }
    internal fun giai(a: JSONArray) = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { runCatching {
        LichTruong.Muc(LocalDate.parse(it.getString("d")), it.getInt("b"), it.getInt("k"), it.getString("m"), it.optString("n"), it.optBoolean("t"), it.optString("h"), it.optBoolean("x"), it.optBoolean("o"), it.optString("l"))
    }.getOrNull() }
    fun tai(c: Context): List<LichTruong.Muc> = runCatching { giai(JSONArray(so(c).getString("ds", "[]"))) }.getOrDefault(emptyList())

    /** Gọi ở luồng nền. Máy chủ cũ hoặc mất mạng thì giữ bản đang có. Trả true khi lịch đổi. */
    fun dongBo(c: Context, nay: LocalDate = LocalDate.now()): Boolean = runCatching {
        val api = Api(c.applicationContext)
        val cua = ma(LichTruong.tai(c).filter { !it.ngay.isBefore(nay) })
        // Máy chưa từng có lịch trường thì không gửi gì, tránh ghi rỗng lên máy chủ.
        if (cua.toString() != so(c).getString("gui", "[]")) {
            api.post("/api/lich-hoc", JSONObject().put("thietBi", (android.os.Build.MODEL ?: "android").take(40)).put("ds", cua))
            so(c).edit().putString("gui", cua.toString()).apply()
        }
        nhan(c, api.getObject("/api/lich-hoc").getJSONArray("ds"))
    }.getOrDefault(false)

    internal fun nhan(c: Context, a: JSONArray): Boolean {
        val moi = ma(giai(a)).toString()
        if (moi == so(c).getString("ds", "[]")) return false
        so(c).edit().putString("ds", moi).apply(); NhacHoc.hen(c); return true
    }

    /** Buổi trùng giờ, cùng môn mà thiếu phòng hoặc liên kết thì bù từ máy khác; buổi máy này chưa có thì thêm. */
    fun bu(may: List<LichTruong.Muc>, chung: List<LichTruong.Muc>): List<LichTruong.Muc> {
        fun trung(a: LichTruong.Muc, b: LichTruong.Muc) = a.ngay == b.ngay && a.bd < b.kt && b.bd < a.kt
        return may.map { m -> chung.firstOrNull { trung(it, m) && it.mon.equals(m.mon, true) }?.let { m.copy(noi = m.noi.ifBlank { it.noi }, link = m.link.ifBlank { it.link }) } ?: m } + chung.filter { x -> may.none { trung(it, x) } }
    }
}
