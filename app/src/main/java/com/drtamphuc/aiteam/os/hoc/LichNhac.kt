package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Buổi học đã đặt thành lời nhắc ở AI Team ("Hôm nay học Nội cơ sở II, 13:00-15:50 (tiết 6-8), trực tuyến, phòng 16.2B").
 * Đọc lại thành ca học để mọi câu hỏi lịch, thẻ học và giờ nhắc dùng chung một nguồn. Không đọc rõ ngày, giờ, tên môn thì bỏ.
 */
object LichNhac {
    private val CA = Regex("""^(Hôm nay|Ngày mai|Mai)?\s*(?:có\s+)?(?:lịch\s+)?(học|thi)\s+(?:(?:SÁNG|CHIỀU|TỐI)\s+)?(.{2,80}?),\s*(\d{1,2})[:gh](\d{2})\s*[-–—]\s*(\d{1,2})[:gh](\d{2})(.*)$""", RegexOption.DOT_MATCHES_ALL)
    private val PHONG = Regex("""(?:tại\s+|(?=[Pp]hòng\s))([^,;]{2,60}?)\s*(?:[,;]|\.?\s*$)""")

    fun doc(text: String, ngayNhac: LocalDate): LichTruong.Muc? {
        val m = CA.find(text.trim().replaceFirstChar { it.uppercase() }.replace(Regex("^Học"), "học").replace(Regex("^Thi"), "thi")) ?: return null
        val (khi, loai, mon, h1, p1, h2, p2, con) = m.destructured
        fun p(h: String, x: String) = (h.toInt() * 60 + x.toInt()).takeIf { h.toInt() < 24 && x.toInt() < 60 }
        val bd = p(h1, p1) ?: return null; val kt = p(h2, p2) ?: return null
        if (kt <= bd) return null
        val duoi = con.replace(Regex("""\(tiết[^)]*\)""", RegexOption.IGNORE_CASE), "")
        val noi = if (duoi.contains("chưa có phòng", true)) "" else PHONG.find(duoi)?.groupValues?.get(1).orEmpty().trim().replaceFirstChar { it.uppercase() }
        return LichTruong.Muc(if (khi.endsWith("ai")) ngayNhac.plusDays(1) else ngayNhac, bd, kt, mon.trim(), noi, thi = loai == "thi", truc = duoi.contains("trực tuyến", true) || duoi.contains("online", true))
    }

    /** Lấy cả lời nhắc đã chạy (đã tắt): buổi học trong ngày vẫn còn đó sau khi nhắc xong. */
    fun docDanhSach(a: JSONArray, nay: LocalDate): List<LichTruong.Muc> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
        val n = runCatching { LocalDate.parse(o.optString("date")) }.getOrNull() ?: return@mapNotNull null
        if (n.isBefore(nay)) null else doc(o.optString("text"), n)
    }.distinct().sortedWith(compareBy({ it.ngay }, { it.bd }))

    /** Lịch trường (One Uni, Google Lịch) thắng; lời nhắc chỉ bù vào ngày giờ mà lịch trường chưa có. */
    fun ghep(truong: List<LichTruong.Muc>, nhac: List<LichTruong.Muc>): List<LichTruong.Muc> =
        truong + nhac.filter { n -> truong.none { it.ngay == n.ngay && it.bd < n.kt && n.bd < it.kt } }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_lich_nhac", Context.MODE_PRIVATE)
    private fun ma(ds: List<LichTruong.Muc>) = JSONArray().apply { ds.forEach { put(JSONObject().put("d", it.ngay.toString()).put("b", it.bd).put("k", it.kt).put("m", it.mon).put("n", it.noi).put("t", it.thi).put("o", it.truc)) } }.toString()

    fun tai(c: Context): List<LichTruong.Muc> = runCatching {
        val a = JSONArray(prefs(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { LichTruong.Muc(LocalDate.parse(it.getString("d")), it.getInt("b"), it.getInt("k"), it.getString("m"), it.optString("n"), it.optBoolean("t"), truc = it.optBoolean("o")) }
    }.getOrDefault(emptyList())

    /** Thay trọn bằng bản mới nhất (xoá ở máy chủ thì máy cũng mất). Trả true khi có thay đổi; hẹn lại giờ nhắc. */
    fun luu(c: Context, ds: List<LichTruong.Muc>): Boolean {
        val moi = ma(ds)
        if (moi == prefs(c).getString("ds", "[]")) return false
        prefs(c).edit().putString("ds", moi).apply()
        NhacHoc.hen(c)
        return true
    }

    /** Gọi ở luồng nền. Mất mạng thì giữ lịch cũ. */
    fun dongBo(c: Context, lay: () -> JSONArray): Boolean {
        val doi = luu(c, docDanhSach(lay(), LocalDate.now()))
        if (doi) tai(c).size.takeIf { it > 0 }?.let { com.drtamphuc.aiteam.os.ngay.NhatKy.ghi(c, "Cập nhật lịch học: $it buổi sắp tới") }
        return doi
    }
}
