package com.drtamphuc.aiteam.os.hoc

import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * "Mai học gì", "mấy giờ thi Nội", "tuần này có lịch học không": trả lời ngay từ lịch trên máy, có mạng hay không.
 * Hỏi nối tiếp "còn thứ 6?" vẫn hiểu khi câu ngay trước là câu lịch học.
 */
object HoiHoc {
    private const val NGAY = "hom nay|sang nay|chieu nay|toi nay|ngay mai|sang mai|chieu mai|mai|ngay kia|mot|thu [2-7]|thu (?:hai|ba|tu|nam|sau|bay)|chu nhat|tuan nay|tuan sau|tuan toi"
    private val HOI = Regex("""^(?:(?:$NGAY) )?(?:(?:em|minh|toi|anh) )?(?:co )?(?:phai )?(?:di )?(?:hoc (?:gi|mon gi|mon nao|o dau|phong nao|may gio|khong)|(?:lich|buoi|tiet|lop) (?:hoc|thi)(?: gi| nao| khong| the nao| ra sao)?|thoi khoa bieu|tiet gi|lop gi|thi (?:gi|mon gi|khong|may gio|phong nao|o dau))(?: (?:$NGAY))?(?: khong| vay| the| nhi| a)?$""")
    private val HOI2 = Regex("""^(?:$NGAY) (?:(?:em|minh|toi|anh) )?(?:hoc|co) (?:nhung |cac |may )?(?:mon|tiet|buoi|lop|ca)(?: (?:gi|nao|nao khong|khong|hoc|may gio))*$""")
    private val XEM = Regex("""^(?:xem|cho (?:em|toi|minh) (?:xem|biet)|kiem tra|bao) (?:lai )?(?:lich hoc|lich thi|thoi khoa bieu)(?: (?:$NGAY))?$""")
    private val KE = Regex("""^(?:(?:buoi|lop|tiet|mon|ca) (?:hoc )?(?:tiep theo|ke tiep|sap toi)(?: la gi| la mon gi| o dau| may gio| luc nao)?|sap (?:toi )?hoc (?:gi|mon gi)|bao gio (?:den gio )?(?:vao )?hoc)$""")
    private val THI = Regex("""^(?:(?:bao gio|khi nao|ngay nao|hom nao|may gio)(?: (?:em|minh|toi|anh))? (?:thi|kiem tra)(?: (.{2,40}))?|(?:em |minh |toi )?(?:con )?(?:bao lau|may ngay)(?: nua)? (?:thi|den ky thi|toi ky thi)(?: (.{2,40}))?|lich thi(?: sap toi)?|sap thi (?:gi|mon gi))$""")
    private val PHU = Regex("""^(?:(?:hoc |vao )?(?:may gio|luc nao|o dau|phong nao|phong may)|(?:hoc )?mon gi|(?:vao|mo) (?:lop|phong|hoc)(?: hoc)?(?: (?:bang cach nao|the nao|ra sao|o dau|bang gi))?|(?:cho (?:em|toi|minh) )?(?:link|lien ket)(?: (?:lop|phong|hoc|vao lop))?(?: (?:dau|o dau|nao))?|ai day|giang vien (?:la )?ai)$""")
    private val VAO = Regex("""^(?:(?:em|toi|minh) )?(?:muon )?(?:vao|mo) (?:lop|phong hoc|lop hoc)(?: (?:dang hoc|toi|truc tuyen|online|ngay|di|nhe|giup|bay gio|cho toi|cho em))*$""")

    /** "Vào lớp": buổi trực tuyến đang học hoặc bắt đầu trong 60 phút tới. null: không phải lệnh này. */
    fun vaoLop(cau: String, h: NhipHoc, luc: LocalDateTime): List<Buoi>? {
        if (!VAO.matches(f(cau))) return null
        val p = luc.hour * 60 + luc.minute
        return h.ngay(luc.toLocalDate()).filter { it.truc && it.kt > p && it.bd <= p + 60 }.take(1)
    }
    private val NOI = Regex("""^(?:con|the|vay|the con) (?:$NGAY)(?: thi sao| sao)?$""")

    private fun f(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    private fun d(n: LocalDate) = "${ThoiKhoaBieu.tenThu(n.dayOfWeek.value)} ${n.dayOfMonth}/${n.monthValue}"
    private fun ca(b: Buoi) = "- ${b.gio()} ${if (b.thi) "**Thi ${b.mon}**" else b.mon}" + (if (b.cho().isBlank()) "" else " · ${b.cho()}") +
        if (b.link.isBlank()) "" else " · [Vào lớp](${b.link})"

    private fun khoang(t: String, nay: LocalDate): List<LocalDate> {
        val hai = nay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val thu = Regex("thu ([2-7]|hai|ba|tu|nam|sau|bay)\\b").find(t)?.groupValues?.get(1)
        return when {
            t.contains("tuan sau") || t.contains("tuan toi") -> (7L..13L).map { hai.plusDays(it) }
            t.contains("tuan nay") -> (0L..6L).map { hai.plusDays(it) }.filter { !it.isBefore(nay) }
            t.contains("ngay kia") || Regex("\\bmot\\b").containsMatchIn(t) -> listOf(nay.plusDays(2))
            thu != null -> listOf(nay.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(when (thu) { "hai", "2" -> 1; "ba", "3" -> 2; "tu", "4" -> 3; "nam", "5" -> 4; "sau", "6" -> 5; else -> 6 }))))
            t.contains("chu nhat") -> listOf(nay.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)))
            Regex("\\bmai\\b").containsMatchIn(t) -> listOf(nay.plusDays(1))
            else -> listOf(nay)
        }
    }

    /** null: không phải câu hỏi lịch học. [noiTiep]: lượt ngay trước là câu trả lời lịch học. */
    fun traLoi(cau: String, h: NhipHoc, luc: LocalDateTime, noiTiep: Boolean = false): String? {
        // "Chiều nay học môn gì, mấy giờ, vào lớp bằng cách nào": một câu nhiều ý, mọi ý đều có sẵn trong lịch.
        val y = cau.split(Regex("[,;?.]| và | va ")).map(::f).filter { it.isNotBlank() }
        val t = if (y.size > 1 && y.drop(1).all { PHU.matches(it) } && (HOI.matches(y[0]) || XEM.matches(y[0]))) y[0] else f(cau)
        val laThi = THI.find(t); val laKe = KE.matches(t)
        if (laThi == null && !laKe && !HOI.matches(t) && !HOI2.matches(t) && !XEM.matches(t) && !(noiTiep && NOI.matches(t))) return null
        if (h.trong) return "Em chưa có lịch học. Mở HIU TMC trong PAOS để nối Google Lịch mà One Uni đồng bộ, hoặc dán thời khoá biểu ở đó."
        if (laThi != null) {
            val mon = laThi.groupValues.drop(1).firstOrNull { it.isNotBlank() }.orEmpty()
            val ds = (0L..60L).flatMap { i -> luc.toLocalDate().plusDays(i).let { n -> h.ngay(n).filter { it.thi && (i > 0 || it.kt > luc.hour * 60 + luc.minute) && (mon.isBlank() || f(it.mon).contains(mon)) }.map { n to it } } }.take(6)
            if (ds.isEmpty()) return "Em chưa thấy lịch thi${if (mon.isBlank()) "" else " môn này"} trong 60 ngày tới trên lịch đã lưu. Trường có thể chưa đăng, hãy kiểm tra trong One Uni."
            return "Lịch thi sắp tới:\n" + ds.joinToString("\n") { (n, b) -> "- ${d(n)} (${KyThi.nhan(ChronoUnit.DAYS.between(luc.toLocalDate(), n)).lowercase()}), ${b.gio()}: **${b.mon}**" + if (b.noi.isBlank()) "" else " · ${b.noi}" }
        }
        if (laKe) return h.keTiep(luc)?.let { (b, den) -> "Buổi kế tiếp, ${d(den.toLocalDate())}:\n" + ca(b) } ?: "Trong 45 ngày tới em không thấy buổi học nào trên lịch đã lưu."
        val ngay = khoang(t, luc.toLocalDate())
        val co = ngay.map { it to h.ngay(it) }.filter { it.second.isNotEmpty() }
        if (co.isEmpty()) return (if (ngay.size == 1) d(ngay[0]) else "Từ ${d(ngay.first())} đến ${d(ngay.last())}") + ": không có buổi học nào trên lịch đã lưu."
        return co.joinToString("\n\n") { (n, b) -> "${d(n)}, ${b.size} buổi:\n" + b.joinToString("\n", transform = ::ca) } +
            if (co.any { (_, b) -> b.any { it.truc && it.link.isBlank() } }) "\n\nLịch chưa ghi liên kết phòng học. Lấy trong One Uni rồi dán một lần ở thẻ buổi học trên Trang chủ." else ""
    }
}
