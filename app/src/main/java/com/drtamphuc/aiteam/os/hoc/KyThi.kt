package com.drtamphuc.aiteam.os.hoc

import com.drtamphuc.aiteam.os.DueDates
import com.drtamphuc.aiteam.os.data.Task
import java.time.LocalDate

/** Kỳ thi/kiểm tra gần nhất, lấy từ chính sổ Việc (người dùng chỉ cần nói "thêm việc thi Dược lý ngày 5/1"). */
object KyThi {
    // So trên chữ có dấu để "thì", "thị" không bị hiểu là "thi".
    private val THI = Regex("""(?<!\p{L})(thi|kiểm tra|kiem tra|osce|vấn đáp|van dap|chạy trạm|chay tram|bảo vệ|bao ve)(?!\p{L})""", RegexOption.IGNORE_CASE)
    private val KHONG = Regex("""(?<!\p{L})(đề thi|de thi|chấm thi|cham thi|kiểm tra (mail|gmail|thư|email|web|máy))(?!\p{L})""", RegexOption.IGNORE_CASE)

    fun gan(ds: List<Task>, nay: LocalDate, trongNgay: Long = 60): Pair<Task, Long>? = ds.filter { !it.done && THI.containsMatchIn(it.title) && !KHONG.containsMatchIn(it.title) }
        .mapNotNull { t -> DueDates.daysLeft(t.due, nay)?.takeIf { it in 0..trongNgay }?.let { t to it } }.minByOrNull { it.second }

    fun nhan(con: Long) = when (con) { 0L -> "Hôm nay"; 1L -> "Ngày mai"; else -> "Còn $con ngày" }
}
