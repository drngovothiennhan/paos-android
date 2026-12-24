package com.drtamphuc.aiteam.os.ngay

import com.drtamphuc.aiteam.os.DueDates
import java.time.LocalDate

/** Bộ lọc nhanh của màn Việc: chạy trên máy, theo hạn của việc. */
enum class LocViec(val nhan: String) {
    TAT_CA("Chưa xong"), DA_XONG("Đã xong"), QUA_HAN("Quá hạn"), HOM_NAY("Hôm nay"), TUAN_NAY("7 ngày tới"), KHONG_HAN("Chưa có hạn");

    fun khop(due: String, nay: LocalDate, done: Boolean = false): Boolean {
        if (done) return this == DA_XONG
        val con = DueDates.daysLeft(due, nay)
        return when (this) {
            TAT_CA -> true
            DA_XONG -> false
            QUA_HAN -> con != null && con < 0
            HOM_NAY -> con == 0L
            TUAN_NAY -> con != null && con in 0..7
            KHONG_HAN -> con == null
        }
    }
}
