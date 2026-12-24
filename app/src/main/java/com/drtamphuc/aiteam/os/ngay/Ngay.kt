package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import com.drtamphuc.aiteam.os.DueDates
import com.drtamphuc.aiteam.os.data.Task
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Vòng một ngày: sáng xem, ngày ghi, tối chốt. Chỉ giữ vài dấu nhỏ trên máy. */
object Ngay {
    private fun prefs(c: Context) = c.getSharedPreferences("paos_ngay", Context.MODE_PRIVATE)

    fun sangBat(c: Context) = prefs(c).getBoolean("sang_bat", true)
    fun batSang(c: Context, on: Boolean) = prefs(c).edit().putBoolean("sang_bat", on).apply()

    /** Lần mở đầu tiên trong buổi sáng (4–11 giờ) thì tự đưa vào màn Sáng nay. */
    fun nenMoSang(c: Context, luc: LocalDateTime) =
        sangBat(c) && luc.hour in 4..10 && prefs(c).getString("mo_sang", "") != luc.toLocalDate().toString()

    fun daMoSang(c: Context, ngay: LocalDate) = prefs(c).edit().putString("mo_sang", ngay.toString()).apply()

    fun xongSang(c: Context, ngay: LocalDate) {
        val cu = prefs(c).getStringSet("ngay_xong", emptySet()).orEmpty()
        if (ngay.toString() !in cu) SoLieu.cong(c, SoLieu.Loai.XEM_SANG, ngay)
        prefs(c).edit().putStringSet("ngay_xong", (cu + ngay.toString()).sortedDescending().take(400).toSet()).apply()
    }

    /** Số ngày liên tiếp đã xem xong màn sáng; hôm nay chưa xem thì tính đến hôm qua. */
    fun chuoi(c: Context, nay: LocalDate): Int {
        val da = prefs(c).getStringSet("ngay_xong", emptySet()).orEmpty()
        var d = if (nay.toString() in da) nay else nay.minusDays(1)
        var n = 0
        while (d.toString() in da) { n++; d = d.minusDays(1) }
        return n
    }

    /** Ba việc chính: trễ và gần hạn trước, việc không hạn sau cùng. */
    fun baViec(ds: List<Task>, nay: LocalDate): List<Task> =
        ds.filter { !it.done }.sortedWith(compareBy<Task> { DueDates.daysLeft(it.due, nay) ?: Long.MAX_VALUE }.thenBy { it.due }).take(3)

    fun doiMai(han: String, nay: LocalDate): String = nay.plusDays(1).toString() + han.drop(10)

    fun ghiXong(c: Context, viec: String, ngay: LocalDate = LocalDate.now()) {
        val cu = if (prefs(c).getString("xong_ngay", "") == ngay.toString()) prefs(c).getString("xong_viec", "").orEmpty() else ""
        // Sự kiện "xong việc" phát lại: không ghi và không đếm hai lần.
        if (viec.replace('\n', ' ') in cu.lines()) return
        runCatching { ThoiQuen.xongViec(c) }
        val moi = (cu.lines() + viec.replace('\n', ' ')).filter { it.isNotBlank() }.joinToString("\n")
        prefs(c).edit().putString("xong_ngay", ngay.toString()).putString("xong_viec", moi).apply()
        SoLieu.cong(c, SoLieu.Loai.VIEC_XONG, ngay)
    }

    fun boXong(c: Context, viec: String, ngay: LocalDate = LocalDate.now()) {
        val truoc = xongTrongNgay(c, ngay)
        val con = truoc.filter { it != viec.replace('\n', ' ') }
        if (prefs(c).getString("xong_ngay", "") == ngay.toString()) prefs(c).edit().putString("xong_viec", con.joinToString("\n")).apply()
        if (con.size < truoc.size) SoLieu.tru(c, SoLieu.Loai.VIEC_XONG, ngay)
    }

    fun xongTrongNgay(c: Context, ngay: LocalDate): List<String> =
        if (prefs(c).getString("xong_ngay", "") != ngay.toString()) emptyList()
        else prefs(c).getString("xong_viec", "").orEmpty().lines().filter { it.isNotBlank() }

    fun khep(c: Context, ngay: LocalDate, loi: String) {
        if (!daKhep(c, ngay)) SoLieu.cong(c, SoLieu.Loai.KHEP_NGAY, ngay)
        luuKhep(c, ngay, loi)
    }
    private fun luuKhep(c: Context, ngay: LocalDate, loi: String) = prefs(c).edit().putString("khep_ngay", ngay.toString()).putString("khep_loi", loi.trim()).apply()
    fun daKhep(c: Context, ngay: LocalDate) = prefs(c).getString("khep_ngay", "") == ngay.toString()

    /** Câu tối qua tự dặn, để sáng nay đọc lại. */
    fun loiHomQua(c: Context, nay: LocalDate): String? =
        prefs(c).getString("khep_loi", "")?.takeIf { it.isNotBlank() && prefs(c).getString("khep_ngay", "") == nay.minusDays(1).toString() }

    fun phutToi(luc: LocalDateTime, gio: Int, phut: Int): Long {
        var den = luc.toLocalDate().atTime(LocalTime.of(gio, phut))
        if (!den.isAfter(luc)) den = den.plusDays(1)
        // Làm tròn lên: nhắc sớm hơn mốc thì hẹn lại sẽ trúng đúng mốc đó và nhắc lặp.
        return (Duration.between(luc, den).toMillis() + 59_999) / 60_000
    }
}
