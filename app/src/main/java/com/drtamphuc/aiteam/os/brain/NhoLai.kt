package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ngay.NhoNhanh
import com.drtamphuc.aiteam.os.ngay.Tien
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * "Nhớ giúp tôi xe gửi ở tầng hầm B2" rồi hôm sau hỏi "xe tôi gửi ở đâu". Ghi và tìm ngay trên máy, gõ có dấu hay không dấu đều hiểu.
 * Lời dặn có ngày giờ thì để bộ nhắc việc làm; sở thích lâu dài thì để trí nhớ của AI Team.
 */
object NhoLai {
    private fun f(s: String) = KhongGian.gon(s).replace(Regex("[^a-z0-9/ ]"), " ").replace(Regex("\\s+"), " ").trim()
    private const val NG = "(?:toi|anh|em|minh|chi|sep|ban|t|tui|cho|giup|ho|gium|dum|voi|nhe|la|rang|lai|giu)"
    private val DAN = Regex("^(?:(?:paos|hat|em|ban|oi|hay|lam on|giup|cho)\\s+)*(?:nho|ghi nho|luu)\\s+(?:(?:giup|ho|gium|dum|cho|lai|la|rang)\\b)(?:\\s+$NG\\b)*\\s*")
    private val CAU_HOI = Regex("\\b(la gi|gi|o dau|dau|khi nao|bao gio|may gio|bao nhieu|the nao|chua|khong)$")

    /** Nội dung cần nhớ, giữ nguyên dấu người dùng gõ; null khi không phải lời dặn nhớ. */
    fun noiDung(cau: String): String? {
        val goc = Normalizer.normalize(cau.trim(), Normalizer.Form.NFC)
        val g = KhongGian.gon(goc).replace(Regex("[,:.]"), " ")
        if (g.length != goc.length || goc.endsWith("?")) return null
        val m = DAN.find(g) ?: return null
        val nd = goc.substring(m.range.last + 1).trim(' ', ',', ':', '-', '.')
        if (nd.length < 6 || ' ' !in nd || CAU_HOI.containsMatchIn(f(nd)) || ViecLoi.laGhiNhoSoThich(f(goc))) return null
        return nd
    }

    private val MO = Regex("\\b(da luu|da chup|vua luu|vua chup|da nho|tim lai|nhac lai|toi dan|anh dan|minh dan|hom truoc (?:toi|anh|minh|em)|em nho|con nho|nho khong|trong khong gian)\\b")
    private val HOI = Regex("\\b(o dau|cho nao|dau roi|dau nhi|dau|khi nao|may gio|bao nhieu|so may|la gi|nao|gi|ai|the nao)\\b")
    private val RIENG = Regex("\\b(toi|anh|minh|em|sep|tui|cua t)\\b")
    private val DEM = ("toi anh em minh sep ban chi tui cua o dau cho nao khi may gio bao nhieu so la gi nao ai the roi nhi a da luu chup vua nho tim lai nhac hom truoc trong khong gian paos con duoc co " +
        "giup ho voi va thi ma cai chiec nay do kia ha vay ay dan hoi xem bai anh noi ve").split(' ').toSet()

    /** Đang hỏi lại điều đã nhờ nhớ hoặc đã lưu. */
    fun laHoiLai(q: String): Boolean = f(q).let { t -> t.length <= 90 && (MO.containsMatchIn(t) || (HOI.containsMatchIn(t) && RIENG.containsMatchIn(t))) && !DAN.containsMatchIn(t) }

    /** Trả lời từ sổ. Không nói rõ "đã lưu" thì chỉ dùng lời chính người dùng dặn, để câu hỏi kiến thức không bị nhầm thành chuyện cũ. */
    fun traLoi(q: String, ds: List<KhongGian.Muc>, nay: LocalDate): String? {
        if (!laHoiLai(q)) return null
        val t = f(q); val ro = MO.containsMatchIn(t)
        val tu = t.split(' ').filter { it.length > 1 && it !in DEM }.distinct()
        if (tu.isEmpty()) return null
        val co = ds.filter { ro || it.app == KhongGian.DAN || it.noi }
        fun diem(m: KhongGian.Muc) = f(m.chu + " " + m.ghiChu + " " + m.the?.chuTim.orEmpty()).split(' ').toSet().let { x -> tu.count { it in x } }
        val khop = co.map { it to diem(it) }.filter { (_, d) -> d > 0 && d * 3 >= tu.size * 2 }.sortedWith(compareByDescending<Pair<KhongGian.Muc, Int>> { it.second }.thenByDescending { it.first.luc })
        val cao = khop.firstOrNull()?.second ?: return null
        // Dặn lại cùng một chuyện ("xe gửi ở B2" rồi "xe gửi ở A1"): điều mới thay điều cũ, chỉ nhắc điều cũ để đối chiếu.
        val thay = LinkedHashMap<String, KhongGian.Muc>(); val cu = HashMap<String, KhongGian.Muc>()
        val con = khop.filter { it.second == cao }.map { it.first }.distinctBy { it.tieu }.filter { m ->
            val de = chuDe(m) ?: return@filter true
            if (de !in thay) { thay[de] = m; true } else { cu.putIfAbsent(de, m); false }
        }
        val chon = con.take(3)
        fun luc(m: KhongGian.Muc) = Instant.ofEpochMilli(m.luc).atZone(ZoneId.systemDefault()).let { z -> z.format(DateTimeFormatter.ofPattern("HH:mm ")) + NhoNhanh.ngayDoc(z.toLocalDate().toString(), nay).let { if (z.toLocalDate() == nay.minusDays(1)) "hôm qua" else it } }
        fun noi(m: KhongGian.Muc) = if (m.app == KhongGian.DAN || m.noi) "“${m.chu.replace(Regex("\\s+"), " ").take(300)}”" else m.tieu + m.the?.tom?.takeIf { it.isNotBlank() }?.let { ": " + it.take(260) }.orEmpty()
        return if (chon.size == 1) chon[0].let { m -> (if (m.app == KhongGian.DAN || m.noi) "Em nhớ, lúc ${luc(m)} mình dặn: " else "Lưu lúc ${luc(m)}: ") + noi(m) + "." .let { if (noi(m).endsWith(".")) "" else it } + (chuDe(m)?.let(cu::get)?.let { " Trước đó, lúc ${luc(it)}, mình dặn: ${noi(it)}, em coi là đã cũ." } ?: "") }
        else "Em thấy ${chon.size} mục:\n" + chon.joinToString("\n") { "- ${luc(it)}: ${noi(it)}" }
    }

    private val NOI_CHUYEN = Regex("\\s(o|la|de|dat|cat|gui|trong|tai|vao|luc|cua)\\s")
    /** Chuyện đang nói tới, phần đứng trước "ở", "là", "để"…: "xe gửi ở tầng hầm B2" nói về "xe". */
    internal fun chuDe(m: KhongGian.Muc): String? {
        if (m.app != KhongGian.DAN && !m.noi) return null
        val t = " " + f(m.chu) + " "
        val moc = NOI_CHUYEN.find(t)?.range?.first ?: return null
        return t.substring(0, moc).split(' ').filter { it.isNotEmpty() && it !in DEM }.sorted().joinToString(" ").takeIf { it.isNotEmpty() }
    }

    private val CHO_DE = Regex("\\b(?:toi|anh|minh|em|sep|tui)\\b.*\\b(?:de|gui|cat|dau|bo|dat)\\b.*\\b(?:o dau|cho nao|dau roi|dau nhi)$|^(?:xe|chia khoa|vi|the|giay to)\\b.*\\b(?:o dau|cho nao|dau roi)$")
    /** Hỏi chỗ để đồ của mình mà sổ chưa có. */
    fun chuaDan(q: String): String? = if (f(q).let { it.length <= 60 && CHO_DE.containsMatchIn(it) }) "Em chưa thấy mình dặn chỗ này. Lần sau nhắn “nhớ giúp tôi …” hoặc chụp một tấm, em nhớ ngay." else null

    private val CHI = Regex("\\b(chi|tieu|chi tieu|xai|tra|chuyen khoan|giao dich)\\b.*\\b(bao nhieu|tong|het may)\\b|\\btong (chi|tieu|giao dich)\\b")
    /** "Tháng này tôi chi bao nhiêu": cộng từ các ảnh giao dịch đã lưu, nói rõ là chỉ tính những gì đã lưu. */
    fun chiTieu(q: String, ds: List<KhongGian.Muc>, nay: LocalDate): String? {
        val t = f(q)
        if (t.length > 80 || !CHI.containsMatchIn(t) || !(RIENG.containsMatchIn(t) || Regex("\\b(thang nay|tuan nay|hom nay)\\b").containsMatchIn(t))) return null
        val tu = when { "hom nay" in t -> nay; "tuan nay" in t -> nay.minusDays(nay.dayOfWeek.value - 1L); else -> nay.withDayOfMonth(1) }
        // Một biên lai chụp hay lưu hai lần chỉ là một khoản: cùng ngày, cùng tiền, cùng chữ.
        val gd = ds.filter { !it.ngay.isBefore(tu) && it.tien != null }.distinctBy { Triple(it.ngay, it.tien, f(it.chinh).filter { c -> c.isLetterOrDigit() }.take(120)) }
        if (gd.isEmpty()) return null
        val chi = gd.filter { !it.laThu }; val thu = gd.filter { it.laThu }
        val ky = when { "hom nay" in t -> "Hôm nay"; "tuan nay" in t -> "Tuần này"; else -> "Tháng này" }
        return "$ky em thấy ${chi.size} khoản chi trong ảnh đã lưu, tổng ${Tien.doc(chi.sumOf { it.tien!! })}." +
            (if (thu.isEmpty()) "" else " Tiền nhận: ${Tien.doc(thu.sumOf { it.tien!! })}.") + "\n" + chi.sortedByDescending { it.luc }.take(5).joinToString("\n") { "- ${it.ngay.dayOfMonth}/${it.ngay.monthValue}: ${Tien.doc(it.tien!!)}" }
    }
}
