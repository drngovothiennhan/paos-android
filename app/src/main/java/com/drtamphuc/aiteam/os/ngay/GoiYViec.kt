package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import java.text.Normalizer
import java.time.LocalDateTime

/**
 * Việc gợi ý từ tin nhắn/thư/thông báo — chạy hoàn toàn trên máy, không gửi nội dung đi đâu.
 * Luật chữ (giống Duet "tác vụ được gợi ý"): tin có dấu hiệu cần làm (hạn, nộp, họp, mời, xác nhận…) thì đề xuất
 * thành việc, hạn lấy bằng bộ đọc ngày giờ [NoiNhanh.han]. Quảng cáo, mã OTP, bản tin bị loại. Người dùng bấm
 * "Thêm" mới thành việc; "Bỏ qua" thì không hiện lại. Không chắc thì không gợi ý (ưu tiên đúng hơn nhiều).
 */
object GoiYViec {
    data class Tin(val key: String, val from: String, val title: String, val text: String, val time: Long)
    data class GoiY(val key: String, val tieuDe: String, val han: String, val nguon: String, val diem: Int, val xemThu: String? = null)

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()

    /** Dấu hiệu "cần làm" và trọng số. Bỏ chữ đơn dễ trùng khi mất dấu ("nho" = nhỏ/nhớ, "han" = Hân/hạn). */
    private val CAN_LAM = listOf(
        "han nop" to 3, "han chot" to 3, "deadline" to 3, "nop truoc" to 3, "gui truoc" to 3, "truoc ngay" to 2,
        "hop" to 2, "cuoc hop" to 3, "giao ban" to 3, "moi tham du" to 3, "kinh moi" to 3, "trieu tap" to 3, "lich hop" to 3,
        "nop" to 2, "bao cao" to 2, "xac nhan" to 2, "phan hoi" to 2, "tra loi" to 1, "dang ky" to 2, "duyet" to 2,
        "can gap" to 3, "khan" to 2, "hen" to 2, "lich truc" to 3, "lich thi" to 3, "lich hoc" to 2, "thanh toan" to 2,
    )
    /** Loại hẳn: quảng cáo, mã xác minh, bản tin, mạng xã hội vô thưởng vô phạt. */
    private val LOAI = Regex(
        "\\b(khuyen mai|giam gia|sale|uu dai|voucher|quang cao|ma otp|otp|ma xac minh|ma xac thuc|verification code|newsletter|ban tin|" +
            "unsubscribe|huy dang ky|flash sale|freeship|livestream|da thich|reacted|liked|binh luan ve|da chia se|ban co thong bao moi|" +
            "sinh nhat cua|goi y ket ban|dang nhap moi|new login|huy hop|huy cuoc hop|hoan hop|tam hoan|huy lich|khong to chuc|bai bo lich|cancelled|canceled)\\b",
    )

    private val mau = CAN_LAM.map { (k, w) -> Regex("\\b" + Regex.escape(k) + "\\b") to w }
    private fun diemChu(f: String): Int = mau.sumOf { (re, w) -> if (re.containsMatchIn(f)) w else 0 }

    fun diem(t: Tin): Int {
        // Thông báo của chính PAOS là kết quả việc đã làm (tóm tắt xong, báo cáo), không phải việc người khác nhờ.
        if (t.from.trim().equals("PAOS", ignoreCase = true)) return 0
        val f = fold(t.title + " " + t.text)
        if (LOAI.containsMatchIn(f)) return 0
        return diemChu(f)
    }

    /** Gợi ý từ danh sách tin; bỏ mục đã bỏ qua/đã thêm, tối đa [toiDa], điểm cao và mới trước. */
    fun goiY(tin: List<Tin>, daXu: Set<String> = emptySet(), luc: LocalDateTime = LocalDateTime.now(), toiDa: Int = 5): List<GoiY> =
        tin.asSequence()
            .filter { it.key !in daXu && (it.title.isNotBlank() || it.text.isNotBlank()) }
            .mapNotNull { t ->
                val d = diem(t)
                if (d < 2) return@mapNotNull null
                if (t.from.trim().equals("Gmail", ignoreCase = true)) {
                    val thu = (t.title + "\n" + t.text).trim()
                    val nhap = ThuChiaSe.doc(thu) ?: return@mapNotNull null
                    val han = ThuChiaSe.hanViec(nhap.han).orEmpty()
                    if (d < 4 && han.isEmpty() && !nhap.canXem) return@mapNotNull null
                    return@mapNotNull GoiY(t.key, nhap.cau, han, "Gmail", d + if (han.isEmpty()) 0 else 2, thu)
                }
                val noi = (t.title + ". " + t.text).trim(' ', '.')
                val (_, han) = NoiNhanh.han(noi, luc)
                // Cần điểm đủ cao; có hạn rõ ràng thì hạ ngưỡng.
                if (d >= 4 || (d >= 2 && han.isNotEmpty())) GoiY(t.key, tieuDe(t), han, t.from.ifBlank { "Thông báo" }, d + if (han.isNotEmpty()) 2 else 0) else null
            }
            // Tin cũ đến muộn: hạn đã qua thì không gợi ý như việc mới.
            .filter { it.han.isBlank() || it.han.take(10) >= luc.toLocalDate().toString() }
            .sortedWith(compareByDescending<GoiY> { it.diem }.thenBy { it.han.ifBlank { "9999" } })
            .distinctBy { Triple(it.nguon, fold(it.tieuDe), it.han) }
            .take(toiDa)
            .toList()

    /** Tiêu đề việc ngắn gọn: "Họp giao ban — Phòng TCCB" hoặc "Trả lời Nga: …". */
    fun tieuDe(t: Tin): String {
        // Tin nhắn app (Zalo, Messenger): tiêu đề thường chỉ là tên người/nhóm, việc nằm ở nội dung.
        val tieuCoViec = diemChu(fold(t.title)) > 0
        val dungNoiDung = t.text.isNotBlank() && (!tieuCoViec || t.title.isBlank())
        val chinh = (if (dungNoiDung) t.text else t.title.ifBlank { t.text }).replace(Regex("\\s+"), " ").trim()
        val ngan = if (chinh.length > 80) chinh.take(77).trimEnd() + "…" else chinh
        val nguoi = (if (dungNoiDung) t.title.ifBlank { t.from } else t.from).trim()
        val f = fold(chinh)
        return when {
            nguoi.isEmpty() || fold(ngan).contains(fold(nguoi)) -> ngan
            dungNoiDung && Regex("\\b(tra loi|phan hoi|xac nhan)\\b").containsMatchIn(f) -> "Trả lời $nguoi: $ngan"
            else -> "$ngan — $nguoi"
        }
    }

    private const val PREFS = "goi_y_viec"
    fun daXu(c: Context): Set<String> = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet("da_xu", emptySet()).orEmpty()
    fun danhDau(c: Context, key: String) {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val moi = (p.getStringSet("da_xu", emptySet()).orEmpty() + key).toList().takeLast(400).toSet()
        p.edit().putStringSet("da_xu", moi).apply()
    }
}
