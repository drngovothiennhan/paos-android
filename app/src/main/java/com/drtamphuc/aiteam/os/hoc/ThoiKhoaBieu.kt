package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Thời khoá biểu của sinh viên: dán đúng đoạn chữ lớp gửi trên Zalo hoặc chụp ảnh lịch rồi quét chữ, PAOS tách thành buổi học hằng tuần.
 * Nằm hoàn toàn trên máy, chạy khi mất mạng. Mọi nơi đọc [LichMay] (Trang chủ, Sáng nay, Trợ lý) tự thấy các buổi này.
 */
object ThoiKhoaBieu {
    /** [thu]: 1 = thứ Hai … 7 = Chủ nhật. [bd], [kt]: phút trong ngày. */
    data class Buoi(val thu: Int, val bd: Int, val kt: Int, val mon: String, val noi: String = "", val thi: Boolean = false, val truc: Boolean = false, val link: String = "", val taiLop: Boolean = false) {
        fun gio() = "${phut(bd)}–${phut(kt)}"
        /** Học trực tuyến mà lịch vẫn ghi phòng: nói rõ cả hai, không để người học tự đoán. */
        fun cho() = when { !truc -> noi.ifBlank { if (taiLop) "Học tại lớp (lịch chưa ghi phòng)" else "" }; noi.length < 6 -> "Học trực tuyến"; else -> "Học trực tuyến (lịch vẫn ghi $noi)" }
    }
    data class KetQua(val buoi: List<Buoi>, val chuaHieu: List<String>)

    fun phut(p: Int) = "%02d:%02d".format(p / 60, p % 60)
    fun tenThu(t: Int) = if (t == 7) "Chủ nhật" else "Thứ ${t + 1}"

    private val THU = Regex("""^[\s\-•*+]*(?:(?:thứ|thu|t)\s*\.?\s*([2-7]|hai|ba|tư|tu|năm|nam|sáu|sau|bảy|bay)|(chủ nhật|chu nhat|cn))(?![\p{L}\d]|:\d)\s*[:.,\-–|]*\s*""", RegexOption.IGNORE_CASE)
    private const val MOT_GIO = """(\d{1,2})\s*(?:[:hg]|giờ)\s*(\d{2})?"""
    private val GIO = Regex("""(?<!\d)$MOT_GIO\s*(?:-|–|—|đến|den|tới|~)\s*$MOT_GIO(?!\d)""", RegexOption.IGNORE_CASE)
    private val NOI = Regex("""(?:[,;|(\-–]\s*|\s)((?:phòng|phong|p\.|giảng đường|giang duong|gđ|hội trường|hoi truong|tại|bệnh viện|bv)(?![\p{L}])\.?\s*[^,;|)]*)\)?""", RegexOption.IGNORE_CASE)
    private val TIET = Regex("""\(?\s*tiết\s*\d+(?:\s*[-–]\s*\d+)?\s*\)?""", RegexOption.IGNORE_CASE)

    private fun soThu(m: MatchResult): Int = if (m.groupValues[2].isNotEmpty()) 7 else when (m.groupValues[1].lowercase()) {
        "2", "hai" -> 1; "3", "ba" -> 2; "4", "tư", "tu" -> 3; "5", "năm", "nam" -> 4; "6", "sáu", "sau" -> 5; else -> 6
    }
    private fun so(gio: String, phut: String): Int? {
        val h = gio.toInt(); val p = phut.ifEmpty { "0" }.toInt()
        return if (h in 0..23 && p in 0..59) h * 60 + p else null
    }

    /** Mỗi dòng một buổi; dòng chỉ có thứ thì áp cho các dòng dưới. Dòng thiếu thứ, giờ hoặc tên môn được trả lại, không đoán. */
    fun doc(chu: String): KetQua {
        val ra = mutableListOf<Buoi>(); val chua = mutableListOf<String>()
        var thu: Int? = null
        chu.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { dong ->
            var con = dong
            THU.find(dong)?.let { thu = soThu(it); con = dong.substring(it.range.last + 1) }
            if (con.isBlank()) return@forEach
            val g = GIO.find(con)
            val bd = g?.let { so(it.groupValues[1], it.groupValues[2]) }
            val kt = g?.let { so(it.groupValues[3], it.groupValues[4]) }
            val phan = if (g == null) con else con.removeRange(g.range)
            val noi = NOI.find(phan)
            val mon = (if (noi == null) phan else phan.removeRange(noi.range)).replace(TIET, " ")
                .replace(Regex("\\(\\s*\\)"), " ").replace(Regex("\\s+"), " ").trim(' ', ',', ';', ':', '-', '–', '|', '.')
            val t = thu
            if (t != null && bd != null && kt != null && kt > bd && mon.length >= 2)
                ra += Buoi(t, bd, kt, mon.take(80), noi?.groupValues?.get(1).orEmpty().trim(' ', ')', '.').take(60))
            else if (con.length >= 4) chua += dong
        }
        return KetQua(ra.distinct().sortedWith(compareBy({ it.thu }, { it.bd })), chua)
    }

    fun viet(ds: List<Buoi>): String = ds.joinToString("\n") { "${tenThu(it.thu)} ${it.gio()} ${it.mon}" + if (it.noi.isBlank()) "" else ", ${it.noi.let { n -> if (NOI.containsMatchIn(", $n")) n else "tại $n" }}" }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_tkb", Context.MODE_PRIVATE)

    fun tai(c: Context): List<Buoi> = runCatching {
        val a = JSONArray(prefs(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Buoi(it.getInt("t"), it.getInt("b"), it.getInt("k"), it.getString("m"), it.optString("n")) }
    }.getOrDefault(emptyList())

    fun luu(c: Context, ds: List<Buoi>) {
        val a = JSONArray(); ds.forEach { a.put(JSONObject().put("t", it.thu).put("b", it.bd).put("k", it.kt).put("m", it.mon).put("n", it.noi)) }
        prefs(c).edit().putString("ds", a.toString()).apply()
        NhacHoc.hen(c)
    }
}
