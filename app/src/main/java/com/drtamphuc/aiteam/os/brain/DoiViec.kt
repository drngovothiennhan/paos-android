package com.drtamphuc.aiteam.os.brain

import android.content.Context
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.ngay.NhatKy
import com.drtamphuc.aiteam.os.ngay.NoiNhanh
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime

/** "Dời việc đó sang 9 giờ", "đổi họp phụ huynh qua thứ sáu", "trả lại như cũ": sửa hạn ngay trên máy, có hoàn tác. Hai việc cùng khớp thì hỏi, không đoán. */
object DoiViec {
    sealed interface Ket { data class Doi(val viec: Task, val han: String) : Ket; data class Hoi(val ds: List<Task>) : Ket }

    private fun f(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase().replace(Regex("[^a-z0-9:/ ]"), " ").replace(Regex("\\s+"), " ").trim()
    private val DOI = Regex("^(?:(?:em|giup|hay|thoi|a|cho|anh|toi|minh) )*(?:doi|chuyen|hoan|lui|dich)(?: lich| gio| ngay| han)? (.*?)\\b(?:sang|qua|den|toi|thanh|vao|lai) (.+)$")
    private val TRO = Regex("^(?:(?:cai|viec|buoi|lich|cuoc|gio|nhac|do|nay|kia|no|vua roi|luc nay|vua nay) ?)*$")
    private val LUI = Regex("^(?:(?:em|thoi) )*(?:hoan tac|tra lai nhu cu|de lai nhu cu|bo cai vua (?:roi|lam)|lui lai)(?: (?:di|giup|nhe|em|anh|toi))*$")

    fun laHoanTac(cau: String) = LUI.matches(f(cau))
    fun laDoi(cau: String, luc: LocalDateTime = LocalDateTime.now()): Boolean = cau.length <= 140 && !cau.trim().endsWith("?") && DOI.find(f(cau))?.let { moc(it.groupValues[2], luc) != null } == true

    /** (ngày hoặc null, giờ hoặc null) trong phần sau chữ "sang/qua". */
    private fun moc(sau: String, luc: LocalDateTime): Pair<LocalDate?, String?>? {
        val h = NoiNhanh.han(sau, luc).second.ifBlank { return null }
        val coNgay = Regex("\\b(mai|mot|nay|hom nay|thu [2-7a-z]+|chu nhat|tuan sau|\\d{1,2}/\\d{1,2})\\b").containsMatchIn(sau)
        return (if (coNgay) LocalDate.parse(h.take(10)) else null) to h.drop(11).ifBlank { null }
    }

    /** [vuaNhac]: việc vừa thêm hay vừa sửa gần nhất, để hiểu "việc đó". null: không phải lệnh dời, hoặc không có việc nào khớp. */
    fun hieu(cau: String, mo: List<Task>, vuaNhac: String?, luc: LocalDateTime): Ket? {
        val m = DOI.find(f(cau)) ?: return null
        val (ngay, gio) = moc(m.groupValues[2], luc) ?: return null
        val ten = m.groupValues[1].trim()
        val vua = if (vuaNhac == null) null else mo.firstOrNull { it.id == vuaNhac || it.localId == vuaNhac }
        val khopHet = if (TRO.matches(ten)) vua?.let { listOf(it) } ?: mo.filter { it.due.isNotBlank() }
        else ten.split(' ').filter { it.length > 1 && it !in setOf("viec", "cuoc", "buoi", "lich", "cai", "do", "nay") }.let { tu -> if (tu.isEmpty()) emptyList() else mo.filter { t -> f(t.title).split(' ').containsAll(tu) } }
        // Nhiều việc cùng khớp mà một việc vừa được nhắc tới thì chính là nó.
        val khop = if (khopHet.size > 1 && vua in khopHet) listOfNotNull(vua) else khopHet
        if (khop.isEmpty()) return null
        if (khop.size > 1) return Ket.Hoi(khop.take(4))
        val t = khop[0]
        val d = ngay ?: t.due.take(10).takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: luc.toLocalDate()
        val g = gio ?: t.due.drop(11).takeIf { it.length == 5 }
        return Ket.Doi(t, d.toString() + (g?.let { " $it" } ?: ""))
    }

    /** Nói kết quả sau khi trả lại, không đọc nguyên dòng nhật ký. */
    fun loiHoanTac(m: NhatKy.Muc, homNay: LocalDate = LocalDate.now()): String {
        val ten = m.chu.removePrefix("Thêm việc: ").removePrefix("Dời ").substringBeforeLast(" sang ").trim()
        return when (m.lui.firstOrNull()?.kieu) {
            "viec-them" -> "Em bỏ việc vừa thêm rồi: ${m.chu.removePrefix("Thêm việc: ").trim()}."
            "viec-han" -> m.lui.first().cu.let { if (it.isBlank()) "Em để lại như cũ rồi: $ten, chưa có hạn." else "Em để lại như cũ rồi: $ten, ${ViecNhe.hanDep(it, homNay)}." }
            "viec-xong" -> "Em mở lại việc đó rồi."
            "ghi-chu" -> "Em bỏ ghi chú vừa thêm rồi."
            else -> "Em đã trả lại như cũ."
        }
    }

    private fun vuaNhac(c: Context) = NhatKy.homNay(c).firstOrNull { !it.daLui && it.lui.any { l -> l.kieu == "viec-them" || l.kieu == "viec-han" } }?.lui?.first()?.id

    /** Câu đáp; null thì để AI Team trả lời như thường. */
    suspend fun lam(c: Context, repo: Repository, cau: String, luc: LocalDateTime = LocalDateTime.now()): String? {
        if (laHoanTac(cau)) {
            val m = NhatKy.homNay(c).firstOrNull { !it.daLui && it.lui.isNotEmpty() } ?: return "Hôm nay em chưa làm gì cần trả lại."
            return if (NhatKy.hoanTac(c, repo, m)) loiHoanTac(m) else "Việc đó đã được sửa ở nơi khác nên em không trả lại được."
        }
        return when (val k = hieu(cau, repo.dao.openTasksNow(), vuaNhac(c), luc)) {
            null -> null
            is Ket.Hoi -> "Có ${k.ds.size} việc khớp, mình dời việc nào ạ?\n" + k.ds.joinToString("\n") { "- ${it.title}" + (if (it.due.isBlank()) "" else ", ${ViecNhe.hanDep(it.due)}") }
            is Ket.Doi -> {
                repo.doiHan(k.viec, k.han)
                NhatKy.ghi(c, "Dời ${k.viec.title.take(80)} sang ${ViecNhe.hanDep(k.han)}", listOf(NhatKy.Lui("viec-han", k.viec.id, k.viec.due)))
                "Em dời rồi: ${k.viec.title}, ${if (k.viec.due.isBlank()) "" else "từ ${ViecNhe.hanDep(k.viec.due)} "}sang ${ViecNhe.hanDep(k.han)}. Nhắn \"trả lại như cũ\" nếu em hiểu nhầm."
            }
        }
    }
}
