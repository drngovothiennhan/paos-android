package com.drtamphuc.aiteam.os.ngay

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** Một câu nói → việc (có hạn), ghi chú hay câu hỏi. Chạy ngay trên máy, không cần mạng; xếp sai thì người dùng đổi một chạm. */
object NoiNhanh {
    enum class Loai(val nhan: String) { VIEC("Việc"), GHI_CHU("Ghi chú"), HOI("Câu hỏi") }
    data class Ket(val loai: Loai, val noiDung: String, val han: String = "")

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()

    private val MO_GHI = listOf("ghi chu", "ghi nho", "ghi lai", "luu ghi chu", "ghi")
    private val MO_VIEC = listOf("them cong viec", "them viec", "viec moi", "tao viec", "nhac viec", "nhac toi", "nhac em", "nhac minh", "nhac anh", "nhac chi", "nhac")
    private val MO_HOI = Regex("^(hoi |tai sao|vi sao|lam sao|the nao|cach nao|giai thich|cho (toi|em) hoi|dinh nghia)")
    private val DUOI_HOI = Regex("(la gi|the nao|nhu the nao|bao nhieu|khong nhi|la sao|ra sao)\\W*$")

    fun phanLoai(cau: String, luc: LocalDateTime = LocalDateTime.now()): Ket {
        val goc = Normalizer.normalize(cau.trim(), Normalizer.Form.NFC)
        val f = fold(goc)
        if (f.length != goc.length) return Ket(Loai.GHI_CHU, goc)
        fun bo(ds: List<String>): String? {
            val p = ds.firstOrNull { f == it || f.startsWith("$it ") || f.startsWith("$it:") } ?: return null
            return goc.substring(p.length).trimStart(' ', ':', ',', '-')
        }
        bo(MO_GHI)?.takeIf { it.isNotBlank() }?.let { return Ket(Loai.GHI_CHU, it) }
        bo(MO_VIEC)?.takeIf { it.isNotBlank() }?.let { r -> val (tieu, han) = han(r, luc); return Ket(Loai.VIEC, tieu, han) }
        if (goc.endsWith("?") || MO_HOI.containsMatchIn(f) || DUOI_HOI.containsMatchIn(f)) {
            return Ket(Loai.HOI, if (f.startsWith("hoi ")) goc.substring(4).trim() else goc)
        }
        val (tieu, han) = han(goc, luc)
        return if (han.isNotEmpty()) Ket(Loai.VIEC, tieu, han) else Ket(Loai.GHI_CHU, goc)
    }

    private val THU = mapOf("hai" to DayOfWeek.MONDAY, "2" to DayOfWeek.MONDAY, "ba" to DayOfWeek.TUESDAY, "3" to DayOfWeek.TUESDAY,
        "tu" to DayOfWeek.WEDNESDAY, "4" to DayOfWeek.WEDNESDAY, "nam" to DayOfWeek.THURSDAY, "5" to DayOfWeek.THURSDAY,
        "sau" to DayOfWeek.FRIDAY, "6" to DayOfWeek.FRIDAY, "bay" to DayOfWeek.SATURDAY, "7" to DayOfWeek.SATURDAY)

    /** Tách giờ và ngày khỏi câu; trả (phần việc còn lại, hạn "yyyy-MM-dd[ HH:mm]" hoặc rỗng). */
    /** "nhắc tôi … lúc 7h15": chữ "tôi" bỏ dấu trùng "tối", đừng biến 7 giờ sáng thành 19 giờ. */
    private fun laToi(cau: String, f: String, m: MatchResult): Boolean {
        if (m.value != "toi") return false
        val goc = cau.substring(m.range.first, m.range.last + 1).lowercase()
        return goc == "tôi" || (goc == "toi" && Regex("\\b(?:nhac|cho|giup|bao|goi|cua|voi)(?: nho)? $").containsMatchIn(f.substring(0, m.range.first)))
    }

    fun han(cau: String, luc: LocalDateTime): Pair<String, String> {
        val cat = mutableListOf<IntRange>()
        val f = fold(cau)
        fun tim(re: String): MatchResult? = Regex(re).find(f)?.takeIf { m -> cat.none { it.first <= m.range.last && m.range.first <= it.last } }?.also { cat += it.range }

        var gio: LocalTime? = null
        tim("\\b(?:luc |vao )?([01]?\\d|2[0-3]) ?(?:gio|h|:)(?: ?([0-5]\\d|ruoi))?(?: (sang|trua|chieu|toi|dem))?(?![a-z0-9])")?.let { m ->
            var g = m.groupValues[1].toInt()
            // "chiều mai 3 giờ", "tối nay lúc 8h": buổi nói trước giờ cũng tính.
            val buoi = m.groupValues[3].ifEmpty { Regex("\\b(sang|trua|chieu|toi|dem)\\b").findAll(f.substring(0, m.range.first)).filterNot { laToi(cau, f, it) }.lastOrNull()?.groupValues?.get(1).orEmpty() }
            if (g < 12 && (buoi == "chieu" || buoi == "toi" || buoi == "dem" || (buoi == "trua" && g < 4))) g += 12
            gio = LocalTime.of(g, if (m.groupValues[2] == "ruoi") 30 else m.groupValues[2].toIntOrNull() ?: 0)
        }
        val nay = luc.toLocalDate()
        var ngay: LocalDate? = null
        // "3 giờ chiều mai", "9 giờ tối nay": chữ ngay sau giờ nói về ngày.
        cat.lastOrNull()?.let { r ->
            Regex("^ (mai|nay)\\b").find(f.substring(r.last + 1))?.let { m ->
                ngay = if (m.groupValues[1] == "mai") nay.plusDays(1) else nay
                cat += (r.last + 1)..(r.last + 1 + m.range.last)
            }
        }
        // "mai" chỉ là ngày mai khi có dấu nói rõ thời điểm, không phải "ô mai", "hoa mai".
        if (ngay == null && tim("\\b(ngay mai|sang mai|trua mai|chieu mai|toi mai)\\b") != null) ngay = nay.plusDays(1)
        if (ngay == null) Regex("(^|(?<![a-z] ))\\bmai\\b|\\bmai(?= (?:luc )?\\d)").find(f)?.let { ngay = nay.plusDays(1); cat += it.range }
        if (ngay == null && tim("\\b(hom nay|chieu nay|toi nay|trua nay|sang nay)\\b") != null) ngay = nay
        val coNgayRo = Regex("\\b[0-3]?\\d/[01]?\\d(?:/\\d{4})?\\b").containsMatchIn(f)
        if (ngay == null) tim("\\b(?:vao )?(?:thu (hai|ba|tu|nam|sau|bay|[2-7])|(chu nhat))\\b")?.let { m ->
            val thu = if (m.groupValues[2].isNotEmpty()) DayOfWeek.SUNDAY else THU.getValue(m.groupValues[1])
            if (!coNgayRo) ngay = nay.with(TemporalAdjusters.next(thu))
        }
        if (ngay == null) tim("\\b(?:han |ngay )?([0-3]?\\d)/([01]?\\d)(?:/(\\d{4}))?\\b")?.let { m ->
            val d = runCatching { LocalDate.of(m.groupValues[3].toIntOrNull() ?: nay.year, m.groupValues[2].toInt(), m.groupValues[1].toInt()) }.getOrNull()
            if (d == null) cat -= m.range else ngay = if (m.groupValues[3].isEmpty() && d.isBefore(nay)) d.plusYears(1) else d
        }
        val g = gio
        // Chỉ nói giờ mà giờ đó đã qua thì là ngày mai.
        if (ngay == null && g != null) ngay = if (g.isAfter(luc.toLocalTime())) nay else nay.plusDays(1)

        val con = StringBuilder(cau)
        cat.sortedByDescending { it.first }.forEach { con.replace(it.first, it.last + 1, " ") }
        val tieu = con.toString().replace(Regex("\\s+"), " ").trim(' ', ',', '-', ':').ifBlank { cau }
        val han = ngay?.let { d -> d.toString() + (g?.let { " %02d:%02d".format(it.hour, it.minute) } ?: "") }.orEmpty()
        return tieu to han
    }
}
