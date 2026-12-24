package com.drtamphuc.aiteam.os.ngay

import com.drtamphuc.aiteam.os.device.LichMay
import java.text.Normalizer

/**
 * Chuẩn bị trước giờ dạy: từ lịch trên máy, tìm buổi dạy/giảng sắp tới (trong [trongPhut] phút)
 * và các buổi học đã ghi có tiêu đề gần nhất để mở lại tài liệu. Chạy trên máy, không gửi lịch đi.
 */
object ChuanBiDay {
    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd').replace('Đ', 'D').lowercase()
    private val DAY = Regex("\\b(day|giang|lop|tiet|hoc phan|bai giang|seminar|thuc tap|lam sang|truc lop|sinh vien|hoc vien|on tap|kiem tra)\\b")
    private val BO = setOf("lop", "day", "giang", "tiet", "bai", "buoi", "hoc", "phan", "cho", "va", "cua", "sinh", "vien", "nam", "the", "nhom")

    fun laBuoiDay(e: LichMay.SuKien): Boolean = !e.caNgay && DAY.containsMatchIn(fold(e.tieu + " " + e.moTa))

    fun sapDay(ds: List<LichMay.SuKien>, bayGio: Long, trongPhut: Int = 180): List<LichMay.SuKien> =
        ds.filter { laBuoiDay(it) && it.batDau > bayGio && it.batDau <= bayGio + trongPhut * 60_000L }.sortedBy { it.batDau }

    private fun tu(s: String) = fold(s).split(Regex("[^a-z0-9]+")).filter { it.length >= 2 && it !in BO }.toSet()

    /** Tiêu đề tài liệu/buổi học khớp chủ đề buổi dạy nhất (chung ít nhất 1 từ có nghĩa), tối đa [toiDa]. */
    fun taiLieuLienQuan(e: LichMay.SuKien, tieuDe: List<String>, toiDa: Int = 3): List<String> {
        val k = tu(e.tieu + " " + e.moTa)
        if (k.isEmpty()) return emptyList()
        return tieuDe.distinct().map { it to (tu(it) intersect k).size }.filter { it.second > 0 }
            .sortedByDescending { it.second }.take(toiDa).map { it.first }
    }
}
