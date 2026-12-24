package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.ngay.KhongGian
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Câu hỏi về chính người dùng (lịch ngày nào, hạn của việc gì): trả lời thẳng từ dữ liệu trên máy, không cần mô hình, máy chủ hay mạng.
 * Dùng chung cho mọi chế độ trả lời. Không có dữ liệu khớp thì trả null để bộ não trả lời.
 */
object HoiNhanh {
    /** Một mốc đã biết: [nguon] là nơi giữ nó ("việc", "lịch", "đã lưu"). */
    data class Moc(val ten: String, val han: String, val nguon: String)

    private fun f(s: String) = KhongGian.gon(s).replace(Regex("[^a-z0-9/ ]"), " ").replace(Regex("\\s+"), " ").trim()

    private val LAM = Regex("\\b(dat|them|tao|doi|huy|xoa|nhac|soan|viet|gui|dich|tom tat|cach|lam sao|the nao de|mo|bat|noi|dong bo)\\b")
    private val HOI_LICH = Regex("\\b(lich|su kien|cuoc hen|hen)\\b.*\\b(gi|nao|khong|the nao|ra sao|chua)\\b|^(xem |cho .*xem )?(lich|su kien)( cua (toi|minh|em|anh))?( hom nay| ngay mai| mai| ngay kia| thu .*| chu nhat.*)$|\\b(co|phai|can) (gi|lam gi|viec gi)( khong)?$|\\b(ban|ranh) (gi )?khong$")
    private val NGAY = Regex("\\b(hom nay|ngay mai|mai|ngay kia|chu nhat|thu (?:hai|ba|tu|nam|sau|bay|[2-7])|\\d{1,2}/\\d{1,2}|(?:sang|trua|chieu|toi) nay)\\b")

    /** Ngày đang hỏi lịch, hoặc null. */
    fun ngayHoi(q: String, nay: LocalDate): LocalDate? {
        val t = f(q)
        if (t.length > 80 || LAM.containsMatchIn(t) || Regex("\\blich (su|trinh dieu tri|tiem chung)\\b").containsMatchIn(t) || !HOI_LICH.containsMatchIn(t)) return null
        val n = NGAY.find(t)?.value ?: return null
        return when {
            n == "mai" || n == "ngay mai" -> nay.plusDays(1)
            n == "ngay kia" -> nay.plusDays(2)
            n == "hom nay" || n.endsWith(" nay") -> nay
            n == "chu nhat" -> nay.with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SUNDAY))
            n.startsWith("thu ") -> nay.with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.of(when (n.drop(4)) { "hai", "2" -> 1; "ba", "3" -> 2; "tu", "4" -> 3; "nam", "5" -> 4; "sau", "6" -> 5; else -> 6 })))
            else -> runCatching { n.split('/').let { (d, m) -> LocalDate.of(nay.year, m.toInt(), d.toInt()) }.let { if (it.isBefore(nay.minusDays(60))) it.plusYears(1) else it } }.getOrNull()
        }
    }

    private fun ten(n: LocalDate, nay: LocalDate) = when (n) { nay -> "Hôm nay"; nay.plusDays(1) -> "Mai"; nay.plusDays(2) -> "Ngày kia"
        else -> listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ nhật")[n.dayOfWeek.value - 1] + " ${n.dayOfMonth}/${n.monthValue}" }

    /** [lich]: dòng "08:00–09:00 Họp khoa". [coLich]: PAOS đang đọc được lịch máy hay thời khoá biểu. */
    fun traLoiNgay(n: LocalDate, nay: LocalDate, lich: List<String>, viec: List<Pair<String, String>>, coLich: Boolean, xung: String): String {
        val den = viec.filter { it.second.take(10) == n.toString() }
        val chuaCo = if (coLich) "" else "\n\nEm chưa đọc được lịch trên máy. Bật ở Kết nối của tôi, Lịch trên máy, là em xem giúp."
        if (lich.isEmpty() && den.isEmpty()) return if (coLich) "${ten(n, nay)} $xung không có lịch hay việc nào tới hạn." else "${ten(n, nay)} chưa có việc nào tới hạn.$chuaCo"
        return buildString {
            append("${ten(n, nay)} $xung có:\n")
            append((lich + den.map { (t, h) -> (h.drop(11).ifBlank { "Hạn trong ngày" }) + " " + t }).distinct().sorted().joinToString("\n") { "- $it" })
        } + chuaCo
    }

    private val KHI_NAO = Regex("\\b(khi nao|bao gio|may gio|ngay nao|hom nao|luc nao|ngay may)\\b")
    private val CHUYEN = Regex("\\b(han|nop|hop|thi|kham|hen|dong|gui|gap|bay|dang ky|bao cao|thuyet trinh|kiem tra|tra|tai kham)\\b")
    private val DEM = "khi nao bao gio may ngay hom luc den toi het la vao vay a nhi ha phai can cua toi minh em anh chi sep ban co cai cho the thi han minh se deadline viec".split(' ').toSet()

    /** "Hạn báo cáo Dược liệu khi nào": các từ cần tìm; null nếu không phải câu hỏi hạn. */
    fun tuHoiHan(q: String): List<String>? {
        val t = f(q)
        if (t.length > 100 || !KHI_NAO.containsMatchIn(t) || !CHUYEN.containsMatchIn(t) || LAM.containsMatchIn(t.replace("dong bo", ""))) return null
        // "thi" là chữ đệm lẫn chuyện thi cử: giữ khi nó đứng đầu câu hoặc trước tên môn.
        return t.replace(KHI_NAO, " ").split(' ').filter { it.isNotBlank() && it !in DEM }.distinct().takeIf { it.isNotEmpty() }
    }

    fun traLoiHan(q: String, moc: List<Moc>, nay: LocalDate): String? {
        val tu = tuHoiHan(q) ?: return null
        fun diem(m: Moc) = f(m.ten).split(' ').toSet().let { x -> tu.count { it in x } }
        val khop = moc.filter { it.han.isNotBlank() && it.han.take(10) >= nay.toString() && diem(it) * 3 >= tu.size * 2 }
            // Chỉ giữ việc khớp nhất: hỏi "báo cáo Dược lý" thì không kèm "báo cáo Dược liệu".
            .let { ds -> ds.maxOfOrNull(::diem)?.let { cao -> ds.filter { diem(it) == cao } }.orEmpty() }
            .sortedBy { it.han }.distinctBy { it.han }.take(3)
        if (khop.isEmpty()) return null
        fun luc(m: Moc) = com.drtamphuc.aiteam.os.ngay.NhoNhanh.ngayDoc(m.han, nay)
        if (khop.size == 1) return khop[0].let { m -> "${m.ten}: ${luc(m)}." + if (m.nguon == "đã lưu") " Em thấy trong nội dung đã lưu, muốn em nhắc thì nói “nhắc tôi” nhé." else "" }
        return khop.joinToString("\n") { "- ${it.ten}: ${luc(it)}" }
    }
}
