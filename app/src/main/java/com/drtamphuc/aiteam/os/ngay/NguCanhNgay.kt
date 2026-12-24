package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import java.time.LocalDateTime

/** Vài dòng về ngày hôm nay gửi kèm câu hỏi, để AI Team trả lời như người biết chuyện: lịch, việc, lời đã dặn. */
object NguCanhNgay {
    private fun ca(b: Buoi) = "${b.gio()} ${if (b.thi) "thi " else ""}${b.mon} (${if (b.truc) "trực tuyến" else b.noi.ifBlank { "tại lớp" }})"

    fun dung(luc: LocalDateTime, nay: List<Buoi>, mai: List<Buoi>, viec: List<Pair<String, String>>, dan: List<String>): String = buildString {
        val p = luc.hour * 60 + luc.minute
        append("Ngày hôm nay của người dùng (dùng khi liên quan, đừng đọc lại cả danh sách):\n")
        append("- Lịch hôm nay: " + (if (nay.isEmpty()) "không có buổi học" else nay.joinToString("; ") { ca(it) + (if (it.kt <= p) ", đã xong" else if (it.bd <= p) ", đang học" else "") }) + "\n")
        append("- Lịch mai: " + (if (mai.isEmpty()) "không có buổi học" else mai.joinToString("; ") { ca(it) }) + "\n")
        append("- Việc đang mở: " + (if (viec.isEmpty()) "không có" else viec.take(5).joinToString("; ") { (t, h) -> t.take(70) + (if (h.isBlank()) "" else ", hạn $h") } + (if (viec.size > 5) "; và ${viec.size - 5} việc khác" else "")))
        if (dan.isNotEmpty()) append("\n- Đã dặn PAOS: " + dan.take(3).joinToString("; "))
    }

    suspend fun lay(c: Context, r: Repository, luc: LocalDateTime = LocalDateTime.now()): String = runCatching {
        val n = NhipHoc.tai(c); val d = luc.toLocalDate()
        dung(luc, n.ngay(d), n.ngay(d.plusDays(1)), r.dao.openTasksNow().map { it.title to it.due }.sortedBy { it.second.ifBlank { "9999" } }, LoiDan.tai(c).filter { !it.ngay.isBefore(d) }.map { "${it.mon} ${it.ngay.dayOfMonth}/${it.ngay.monthValue}: ${it.cau.take(160)}" })
    }.getOrDefault("")
}
