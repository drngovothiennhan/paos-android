package com.drtamphuc.aiteam.os.lesson

import com.drtamphuc.aiteam.os.lesson.LessonStore.dong
import com.drtamphuc.aiteam.os.lesson.LessonStore.moc

/**
 * Phân tích cuộc họp ngay trên máy, không cần mạng hay AI: gom các mốc theo loại, trang học lâu nhất,
 * chữ ghi trên PDF, ghi chú tay và việc nên làm sau cuộc họp. Dùng khi chưa có bản tóm tắt AI.
 */
object PhanTichBuoiHoc {
    /** Thời gian (giây) dừng ở mỗi trang, theo dòng thời gian trang đã mở. */
    fun thoiGianTrang(pages: List<Pair<Int, Int>>, dur: Int): Map<Int, Int> {
        val kq = linkedMapOf<Int, Int>()
        val ds = pages.sortedBy { it.first }
        ds.forEachIndexed { i, (s, p) ->
            val het = ds.getOrNull(i + 1)?.first ?: maxOf(dur, s)
            kq[p] = (kq[p] ?: 0) + (het - s).coerceAtLeast(0)
        }
        return kq
    }

    fun markdown(m: LessonStore.Meta, ghiTrenPdf: String = "", danhDauKhac: List<Int> = emptyList()): String = buildString {
        val theoLoai = m.ghi.groupBy { it.loai }
        val tg = thoiGianTrang(m.pages, m.dur)
        appendLine("## Tổng quan")
        if (m.dur > 0) appendLine("- Thời lượng ghi âm: ${moc(m.dur)}")
        if (tg.isNotEmpty()) appendLine("- Trang PDF đã mở: ${tg.keys.sorted().joinToString(", ")}")
        appendLine("- Mốc ghi nhanh: ${m.ghi.size}" + if (theoLoai.isNotEmpty()) " (" + theoLoai.entries.joinToString(", ") { "${LessonStore.tenLoai(it.key)} ${it.value.size}" } + ")" else "")
        if (danhDauKhac.isNotEmpty()) appendLine("- Đánh dấu từ thông báo: " + danhDauKhac.joinToString(", ") { moc(it) })
        fun muc(tieuDe: String, loai: String) {
            val ds = theoLoai[loai].orEmpty()
            if (ds.isEmpty()) return
            appendLine(); appendLine("## $tieuDe")
            ds.sortedBy { it.s }.forEach { appendLine(it.dong()) }
        }
        muc("Định nghĩa đã đánh dấu", "dinh-nghia")
        muc("Điểm quan trọng", "quan-trong")
        muc("Nội dung sẽ thi", "thi")
        muc("Cần hỏi lại giảng viên", "cau-hoi")
        muc("Ghi nhanh", "ghi")
        val lau = tg.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(3)
        if (lau.isNotEmpty()) {
            appendLine(); appendLine("## Trang giảng lâu nhất")
            lau.forEach { appendLine("- Trang ${it.key}: ${moc(it.value)}") }
        }
        if (ghiTrenPdf.isNotBlank()) { appendLine(); appendLine("## " + ghiTrenPdf.trim().removePrefix("Ghi chú trên PDF:").let { "Ghi trên PDF" + it }) }
        if (m.notes.isNotBlank()) { appendLine(); appendLine("## Ghi chú tay"); appendLine(m.notes.trim()) }
        appendLine(); appendLine("## Việc nên làm sau cuộc họp")
        val viec = buildList {
            theoLoai["cau-hoi"]?.let { add("Hỏi lại giảng viên ${it.size} điểm đã đánh dấu \"Cần hỏi lại\".") }
            theoLoai["thi"]?.let { add("Ôn kỹ ${it.size} phần giảng viên nói sẽ thi" + it.mapNotNull { g -> g.p }.distinct().sorted().let { p -> if (p.isEmpty()) "." else " (trang ${p.joinToString(", ")})." }) }
            theoLoai["dinh-nghia"]?.let { add("Học thuộc ${it.size} định nghĩa đã đánh dấu.") }
            if (lau.isNotEmpty()) add("Đọc lại trang ${lau.joinToString(", ") { it.key.toString() }} (giảng lâu nhất).")
            add("Nghe lại các mốc đã đánh dấu: chạm vào mốc trong tab Mốc để nhảy tới đúng chỗ.")
        }
        viec.forEach { appendLine("- $it") }
    }.trimEnd()

    /** Lời nhờ AI (của người dùng) tóm tắt khi không có lời chép: chỉ dựa vào ghi chú và mốc. */
    fun loiNhoAi(m: LessonStore.Meta, ghiTrenPdf: String): String = TomTatHoc.loi(m, null, ghiTrenPdf)
}
