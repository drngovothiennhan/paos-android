package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.hoc.LichTruong.Muc
import com.drtamphuc.aiteam.os.ngay.Nhac
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lịch trường lấy từ Google Lịch: One Uni đồng bộ vào Google Lịch, Android tự đưa về máy, PAOS chỉ cần quyền đọc lịch.
 * Không đọc màn hình, không cần ảnh chụp.
 */
object LichGoogle {
    private const val SO_NGAY = 60L
    private val DAU_HIEU = Regex("""tiết\s*\d|mã lớp|lớp học phần|học phần|lịch học|lịch thi|lịch trực tuyến|one\s?uni|giảng viên|môn học""", RegexOption.IGNORE_CASE)
    private val THI = Regex("""^[^\p{L}\d]*(?:lịch\s+)?thi(?!\p{L})|lịch thi|giờ thi""", RegexOption.IGNORE_CASE)
    private val NGHI = Regex("""(?<!\p{L})(huỷ|hủy|nghỉ học|tạm ngưng|tạm hoãn|hoãn)(?!\p{L})""", RegexOption.IGNORE_CASE)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_lich_google_truong", Context.MODE_PRIVATE)
    fun lichDaChon(c: Context): Long? = prefs(c).getLong("id", -1L).takeIf { it >= 0 }
    fun chon(c: Context, id: Long?) = prefs(c).edit().putLong("id", id ?: -1L).putBoolean("daNhan", false).apply()
    /** Lần gần nhất có tìm thấy buổi học trong Google Lịch. */
    fun daNhan(c: Context) = LichMay.coQuyen(c) && prefs(c).getBoolean("daNhan", false)

    /** [rieng]: người dùng đã chỉ đúng lịch của trường nên nhận mọi sự kiện có giờ; không thì chỉ nhận sự kiện có dấu hiệu buổi học. */
    fun chuyen(ds: List<LichMay.SuKien>, rieng: Boolean, z: ZoneId = ZoneId.systemDefault()): List<Muc> = ds.mapNotNull { e ->
        if (e.caNgay || (!rieng && !DAU_HIEU.containsMatchIn(e.tieu + "\n" + e.noi + "\n" + e.moTa))) return@mapNotNull null
        val a = Instant.ofEpochMilli(e.batDau).atZone(z); val b = Instant.ofEpochMilli(e.ketThuc).atZone(z)
        val t = LichTruong.tach(e.tieu); val mon = t.mon
        // One Uni ghi phòng Teams trong mô tả sự kiện (xem lịch thật 22/12): lấy luôn, người học không phải dán.
        val link = com.drtamphuc.aiteam.os.ngay.HopLich.linkHop(e.noi + "\n" + e.moTa).orEmpty()
        val noi = e.noi.trim().takeUnless { it.equals("Phòng", true) }.orEmpty() // One Uni để trống phòng thì chỉ còn chữ "Phòng"
        if (a.toLocalDate() != b.toLocalDate() || !b.isAfter(a) || mon.length < 2) return@mapNotNull null
        Muc(a.toLocalDate(), a.hour * 60 + a.minute, b.hour * 60 + b.minute, mon.take(80), noi.take(60),
            THI.containsMatchIn(e.tieu) || Regex("lịch thi|giờ thi", RegexOption.IGNORE_CASE).containsMatchIn(e.moTa), ma = t.ma, nghi = NGHI.containsMatchIn(e.tieu), truc = t.truc || link.isNotBlank(), link = link)
    }.distinct()

    /** Cùng giờ và tên buổi học nằm trong tên sự kiện: là một buổi, giữ bản của Google Lịch (có mô tả, liên kết). */
    fun boTrung(may: List<LichMay.SuKien>, hoc: List<LichMay.SuKien>): List<LichMay.SuKien> {
        fun cung(a: LichMay.SuKien, h: LichMay.SuKien) = a.batDau == h.batDau && a.ketThuc == h.ketThuc && a.tieu.contains(h.tieu.removePrefix("Thi ").trim(), ignoreCase = true)
        // Liên kết lớp người học đã dán nằm ở bản của PAOS: chép sang để thẻ "Mở phòng họp" thấy được. Tên thì dùng bản sạch.
        return may.map { a -> hoc.firstOrNull { cung(a, it) }?.let { h -> a.copy(tieu = h.tieu, noi = h.noi.ifBlank { a.noi }, moTa = (a.moTa + "\n" + h.moTa).trim()) } ?: a } + hoc.filter { h -> may.none { cung(it, h) } }
    }

    /** Đọc lại lịch trường; trả về số buổi thấy được. Chưa có quyền hoặc không thấy buổi nào thì giữ nguyên lịch đang có. */
    @Synchronized fun dongBo(c: Context, nay: LocalDate = LocalDate.now()): Int {
        if (!LichMay.coQuyen(c)) return 0
        val id = lichDaChon(c)
        val moi = chuyen(LichMay.trongKhoang(c, nay, nay.plusDays(SO_NGAY), id), id != null)
        if (moi.isEmpty()) return 0
        val quen = prefs(c).getBoolean("daNhan", false)
        // Lần đầu chỉ thay phần Google Lịch có, không báo "thay đổi" so với lịch nhập tay trước đó.
        val khoang = if (quen) nay..nay.plusDays(SO_NGAY - 1) else moi.minOf { it.ngay }..moi.maxOf { it.ngay }
        val doi = LichTruong.nhap(c, moi, khoang, nay)
        prefs(c).edit().putBoolean("daNhan", true).apply()
        if (quen && doi.isNotEmpty()) Nhac.bao(c, 4604, "Lịch trường thay đổi (${doi.size})", doi.take(5).joinToString("\n"), "hiu-tmc")
        return moi.size
    }
}
