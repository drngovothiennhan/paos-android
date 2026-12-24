package com.drtamphuc.aiteam.os.ngay

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** Chỉ phân tích văn bản được chọn. Không gọi trợ lý, mở liên kết hoặc thi hành lệnh từ thư. */
object ThuChiaSe {
    data class Nhap(val cau: String, val han: String, val canXem: Boolean)

    private val trich = Regex("""(?i)^(?:>|-+\s*(?:original message|forwarded message|thư được chuyển tiếp|thư gốc)|on .+ wrote:|vào .+ đã viết:|begin forwarded message:)""")
    private val ngay = Regex("""(?<![\d/.-])(\d{1,2})[/.-](\d{1,2})(?:[/.-](\d{4}))?(?![\d/.-]\d|\d)""")
    private val moc = Regex("""(?i)\b(?:hạn|deadline|trước|chậm nhất|muộn nhất|gia hạn|dời đến)\b""")
    private val gio = Regex("""(?iu)\b(\d{1,2})[ \t]*(?:h|:|giờ)(?:[ \t]*(\d{2})(?![/.-]\d))?\b""")
    private val doi = Regex("""(?i)\b(?:dời|đổi hạn|thay đổi|gia hạn|hạn cũ|hủy|huỷ|hôm nay|mai|thứ [2-7]|chủ nhật|chiều|tối|sáng|trưa|am|pm)\b""")
    private val dangNgay = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val dangGio = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

    fun doc(chu: String): Nhap? {
        val dong = chu.take(16000).lineSequence().map { it.trim() }.takeWhile { !trich.containsMatchIn(it) }
            .filter { it.isNotBlank() }.take(120).toList()
        val noi = dong.joinToString("\n")
        fun diem(s: String) = GoiYViec.diem(GoiYViec.Tin("", "", "", s, 0))
        if (diem(noi) < 2) return null
        val cau = dong.maxByOrNull { diem(it) } ?: return null
        val ds = ngay.findAll(noi).toList()
        val luc = gio.findAll(noi).toList()
        val m = ds.singleOrNull()
        val d = m?.groupValues
        // Không suy ra năm, chọn một trong hai hạn, hay lấy ngày trong tiêu đề thư làm hạn.
        val ro = d != null && d[3].isNotEmpty() && moc.containsMatchIn(cau.substringBefore(m.value)) &&
            ngay.containsMatchIn(cau) && !doi.containsMatchIn(noi) && luc.size <= 1 &&
            (luc.isEmpty() || gio.containsMatchIn(cau)) && chu.length <= 16000 && dong.size < 120
        val han = if (ro && d != null) runCatching {
            val date = LocalDate.of(d[3].toInt(), d[2].toInt(), d[1].toInt())
            val time = luc.singleOrNull()?.groupValues
            date.format(dangNgay) + if (time == null) "" else " " +
                LocalTime.of(time[1].toInt(), time[2].ifEmpty { "00" }.toInt()).format(dangGio)
        }.getOrNull() else null
        return Nhap(cau.take(180), han.orEmpty(), han == null && (ds.isNotEmpty() || luc.isNotEmpty() || moc.containsMatchIn(noi) || doi.containsMatchIn(noi)))
    }

    /** Đổi hạn đã duyệt sang định dạng của Việc. null là sai cú pháp. */
    fun hanViec(chu: String): String? = runCatching {
        val s = chu.trim()
        val d = LocalDate.parse(s.substringBefore(' '), dangNgay)
        require(d.year in 1..9999)
        d.toString() + if (' ' in s) " " + LocalTime.parse(s.substringAfter(' '), dangGio).format(dangGio) else ""
    }.getOrNull()
}
