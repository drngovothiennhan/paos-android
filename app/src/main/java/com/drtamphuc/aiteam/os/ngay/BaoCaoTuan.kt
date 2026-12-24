package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import com.drtamphuc.aiteam.os.ngay.SoLieu.Loai
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/** Báo cáo tuần (thứ Hai đến Chủ nhật) từ các con số đếm trên máy. Chỉ nói điều đã đo, không ước tính. */
object BaoCaoTuan {
    data class Tuan(val tu: LocalDate, val den: LocalDate, val so: Map<Loai, Int>, val truoc: Map<Loai, Int>, val soNgayHoatDong: Int) {
        fun chenh(l: Loai) = (so[l] ?: 0) - (truoc[l] ?: 0)
        val trong get() = so.values.all { it == 0 }
    }

    fun tinh(c: Context, ngay: LocalDate): Tuan {
        val tu = ngay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val den = tu.plusDays(6)
        fun gom(a: LocalDate, b: LocalDate) = Loai.values().associateWith { SoLieu.dem(c, it, a, b) }
        return Tuan(tu, den, gom(tu, den), gom(tu.minusDays(7), tu.minusDays(1)), SoLieu.ngayCoHoatDong(c, tu, den))
    }

    private val DM = DateTimeFormatter.ofPattern("dd/MM")

    private fun soSanh(b: Tuan, l: Loai): String {
        val t = b.truoc[l] ?: 0
        if (t == 0) return ""
        val d = b.chenh(l)
        return when {
            d > 0 -> " (tuần trước $t, tăng $d)"
            d < 0 -> " (tuần trước $t, giảm ${-d})"
            else -> " (bằng tuần trước)"
        }
    }

    fun vanBan(b: Tuan): String {
        val dau = "Tuần ${b.tu.format(DM)}–${b.den.format(DM)}"
        if (b.trong) return "$dau: chưa có số liệu. Dùng PAOS vài ngày rồi xem lại."
        val dong = mutableListOf("$dau · hoạt động ${b.soNgayHoatDong}/7 ngày")
        fun them(l: Loai, f: (Int) -> String) { val n = b.so[l] ?: 0; if (n > 0) dong += "• " + f(n) + soSanh(b, l) }
        them(Loai.VIEC_XONG) { "Xong $it việc" }
        them(Loai.XEM_SANG) { "Xem buổi sáng $it ngày" }
        them(Loai.KHEP_NGAY) { "Khép ngày $it ngày" }
        them(Loai.HOI_TRO_LY) { "Hỏi trợ lý $it lần" }
        them(Loai.DAY_LAI) { "Dạy lại $it lần (PAOS nhớ để lần sau làm đúng)" }
        return dong.joinToString("\n")
    }

    /** Kể lại tuần từ chính điều bạn đã lưu và đã dặn. Chỉ trích lại, không suy đoán tâm trạng hay kết luận thay bạn. */
    fun keLai(ds: List<KhongGian.Muc>, tu: LocalDate, den: LocalDate, nay: LocalDate): String {
        val t = ds.filter { it.ngay in tu..den }; if (t.isEmpty()) return ""
        val ra = mutableListOf<String>()
        val dan = t.filter { it.app == KhongGian.DAN || it.noi }.sortedByDescending { it.luc }
        if (dan.isNotEmpty()) ra += "• Bạn đã dặn ${dan.size} điều, gần nhất: “${ViecCat.cat(dan.first().chu.replace(Regex("\\s+"), " ").trim(), 70)}”"
        val chi = t.filter { it.tien != null && !it.laThu }
        if (chi.isNotEmpty()) ra += "• Chi ${Tien.doc(chi.sumOf { it.tien!! })} qua ${chi.size} giao dịch đã lưu"
        val loai = t.filter { it !in dan && it !in chi }.groupingBy { it.loaiMuc(nay) }.eachCount().filterKeys { it != "Ghi nhận" && it != "Có ngày hẹn" }.entries.sortedByDescending { it.value }.take(3)
        if (loai.isNotEmpty()) ra += "• Quan tâm nhiều: " + loai.joinToString(", ") { "${it.key.lowercase()} (${it.value})" }
        t.mapNotNull { m -> m.hen(nay)?.takeIf { it >= nay }?.let { it to m } }.minByOrNull { it.first }?.let { (n, m) -> ra += "• Còn chờ: ${ViecCat.cat(m.tieu, 60)}, ${NhoNhanh.ngayDoc(n.toString())}" }
        return ra.joinToString("\n")
    }

    /** Bản đầy đủ: số đếm rồi tới phần kể lại. Không gian đang khoá thì không kể nội dung. */
    fun ca(c: Context, ngay: LocalDate): String {
        val b = tinh(c, ngay); val ke = if (com.drtamphuc.aiteam.os.ui.KhoaKhongGian.bat(c)) "" else keLai(KhongGian.doc(c), b.tu, b.den, ngay)
        return if (ke.isBlank()) vanBan(b) else if (b.trong) "Tuần ${b.tu.format(DM)}–${b.den.format(DM)}\n$ke" else vanBan(b) + "\n" + ke
    }
}
