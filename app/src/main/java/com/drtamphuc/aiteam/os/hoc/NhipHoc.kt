package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Một nguồn duy nhất cho mọi nơi hỏi "ngày này học gì": lịch trường theo ngày thật, cộng thời khoá biểu hằng tuần tự dán. */
class NhipHoc(private val tkb: List<Buoi>, private val truong: List<LichTruong.Muc>, private val daXong: Set<String> = emptySet()) {
    val trong get() = tkb.isEmpty() && truong.isEmpty()

    /** Lịch trường thắng: buổi hằng tuần trùng giờ với một ca của trường (kể cả ca báo nghỉ) thì bỏ. */
    fun ngay(n: LocalDate): List<Buoi> {
        val t = truong.filter { it.ngay == n }
        return (t.filter { !it.nghi }.map { it.buoi() } + tkb.filter { b -> b.thu == n.dayOfWeek.value && t.none { it.bd < b.kt && b.bd < it.kt } }).sortedBy { it.bd }
    }

    private fun toi(luc: LocalDateTime, soNgay: Long) = (0..soNgay).asSequence().flatMap { d ->
        val n = luc.toLocalDate().plusDays(d); ngay(n).asSequence().map { it to n.atTime(it.bd / 60, it.bd % 60) }
    }

    fun keTiep(luc: LocalDateTime): Pair<Buoi, LocalDateTime>? = toi(luc, 45).firstOrNull { it.second.isAfter(luc) }
    fun thiKe(luc: LocalDateTime): Pair<Buoi, LocalDateTime>? = toi(luc, 60).firstOrNull { it.first.thi && it.second.isAfter(luc) }

    /** Buổi đang học, hoặc sắp vào trong 30 phút: dùng để điền sẵn tên môn khi mở màn ghi bài. */
    fun dangHoc(luc: LocalDateTime): Buoi? {
        val p = luc.hour * 60 + luc.minute
        return ngay(luc.toLocalDate()).filter { p >= it.bd - 30 && p < it.kt && KetThucLop.khoa(luc.toLocalDate(), it) !in daXong }.maxByOrNull { it.bd }
    }

    data class Moc(val luc: LocalDateTime, val buoi: Buoi, val den: LocalDateTime)

    /** Lần nhắc kế tiếp: học nhắc trước 30 phút (trực tuyến thêm 5 phút), tan học 5 phút thì mời ôn; thi nhắc 19 giờ tối hôm trước và trước 60 phút. */
    fun mocKe(luc: LocalDateTime): Moc? = toi(luc, 45).flatMap { (b, den) ->
        (when {
            b.thi -> listOf(den.toLocalDate().minusDays(1).atTime(19, 0), den.minusMinutes(60))
            b.truc -> listOf(den.minusMinutes(NhacHoc.SOM), den.minusMinutes(5)) // vào phòng trực tuyến cần nhắc thêm sát giờ
            else -> listOf(den.minusMinutes(NhacHoc.SOM))
        } + if (b.thi) emptyList() else listOf(den.plusMinutes((b.kt - b.bd + 5).toLong()))).asSequence().map { Moc(it, b, den) }
    }.filter { it.luc.isAfter(luc) }.minByOrNull { it.luc }

    fun suKien(n: LocalDate, z: ZoneId = ZoneId.systemDefault(), link: (String) -> String = { "" }): List<LichMay.SuKien> = ngay(n).map {
        fun ms(p: Int) = n.atTime(p / 60, p % 60).atZone(z).toInstant().toEpochMilli()
        LichMay.SuKien(ms(it.bd), ms(it.kt), (if (it.thi) "Thi " else "") + it.mon, false, it.cho(), it.link.ifBlank { if (it.truc) link(it.mon) else "" })
    }

    companion object { fun tai(c: Context) = NhipHoc(ThoiKhoaBieu.tai(c), LichNhac.ghep(LichChung.bu(LichTruong.tai(c), LichChung.tai(c)), LichNhac.tai(c)), KetThucLop.khoaXong(c)) }
}
