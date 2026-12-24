package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.hoc.MachHoc
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Chủ động có chừng mực: mỗi lúc chỉ một đề xuất, nói rõ vì sao, và người dùng tắt được từng loại. */
object DeXuat {
    /** [chu] nói đúng việc sẽ làm khi bấm Làm; [lyDo] vì sao đề xuất lúc này. [ds]: mã các mục liên quan. */
    data class UngVien(val khoa: String, val loai: String, val diem: Int, val chu: String, val lyDo: String, val ds: List<String> = emptyList())

    /** Thẻ của bộ não trung tâm, rút gọn để hàm chọn không phụ thuộc giao diện. */
    data class The(val id: String, val kind: String, val title: String, val body: String)

    private val TEN = mapOf(
        "lien-ket" to "Liên kết lớp trực tuyến", "viec-giao" to "Việc được giao trong buổi học", "on-the" to "Ôn thẻ",
        "viec-qua-han" to "Việc quá hạn", "viec-mai" to "Việc đến hạn ngày mai", "tin" to "Việc gợi ý từ tin nhắn",
        "nao-nuoc" to "Uống nước", "nao-van-dong" to "Vận động", "nao-ngu" to "Giờ ngủ", "nao-pin" to "Pin yếu", "nao-mua" to "Trời mưa", "nao-nong" to "Trời nóng",
        "don-may" to "Bộ nhớ máy sắp đầy", "nao-chao-sang" to "Chào buổi sáng", "nao-tong-ket" to "Tổng kết ngày",
    )
    fun cacLoai(): Map<String, String> = TEN
    fun tenLoai(loai: String) = TEN[loai] ?: "Nhắc chung"

    private fun gon(s: String) = com.drtamphuc.aiteam.os.brain.ViecNhe.rutGon(s, 60)

    fun ungVien(viec: List<Task>, nhip: NhipHoc, homNay: List<MachHoc.BuoiDaHoc>, daXuGiao: Set<String>, theDenHan: Int, tin: List<GoiYViec.GoiY>, the: List<The>,
                luc: LocalDateTime, coLink: (ThoiKhoaBieu.Buoi) -> Boolean): List<UngVien> {
        val nay = luc.toLocalDate(); val phut = luc.hour * 60 + luc.minute
        val ra = mutableListOf<UngVien>()
        nhip.ngay(nay).firstOrNull { it.truc && it.bd > phut && it.bd - phut <= 180 && !coLink(it) }?.let { b ->
            ra += UngVien("lien-ket|$nay|${b.bd}", "lien-ket", 100, "Lấy liên kết lớp ${b.mon}", "Lớp trực tuyến bắt đầu lúc ${ThoiKhoaBieu.phut(b.bd)}, máy chưa có liên kết vào phòng.", listOf(b.mon))
        }
        homNay.firstOrNull { it.token !in daXuGiao && MachHoc.viecGiao(it.md).isNotEmpty() }?.let { b ->
            val v = MachHoc.viecGiao(b.md)
            ra += UngVien("viec-giao|${b.token}", "viec-giao", 90, "Thêm ${v.size} việc được giao vào sổ, hạn 3 ngày", "Buổi ${gon(b.ten)} vừa học có giao: ${gon(v.first())}" + (if (v.size > 1) " và ${v.size - 1} việc khác." else "."), listOf(b.token))
        }
        val coThe = homNay.firstOrNull { MachHoc.the(listOf(it)).isNotEmpty() }
        if (theDenHan > 0) ra += UngVien("on-the|$nay", "on-the", if (luc.hour >= 18) 85 else 40, "Ôn $theDenHan thẻ đến hạn", if (coThe != null) "Có thẻ của buổi ${gon(coThe.ten)} học hôm nay, ôn trong ngày nhớ lâu hơn." else "Các thẻ này đã tới ngày ôn lại.")
        fun con(t: Task) = runCatching { ChronoUnit.DAYS.between(nay, LocalDate.parse(t.due.take(10))) }.getOrNull()
        val qua = viec.filter { !it.done && (con(it) ?: 0) < 0 }
        if (qua.isNotEmpty()) ra += UngVien("viec-qua-han|$nay", "viec-qua-han", 80,
            if (qua.size == 1) "Dời “${gon(qua[0].title)}” sang mai" else "Dời ${qua.size} việc quá hạn sang mai",
            if (qua.size == 1) "Đã quá hạn ${-con(qua[0])!!} ngày mà chưa đánh dấu xong." else "Quá hạn lâu nhất là “${gon(qua.minBy { it.due }.title)}”.", qua.map { it.id })
        tin.firstOrNull { it.xemThu == null }?.let { g ->
            ra += UngVien("tin|${g.key}", "tin", if (g.han.isNotBlank()) 70 else 55, "Thêm việc “${gon(g.tieuDe)}”", "Thấy trong tin từ ${g.nguon}" + (if (g.han.isNotBlank()) ", hạn ${com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(g.han, nay)}." else "."), listOf(g.key))
        }
        viec.firstOrNull { !it.done && con(it) == 1L }?.takeIf { luc.hour >= 15 }?.let { t ->
            ra += UngVien("viec-mai|$nay|${t.id}", "viec-mai", 65, "Nhờ PAOS chuẩn bị “${gon(t.title)}”", "Việc này đến hạn ngày mai.", listOf(t.id))
        }
        // Việc đến hạn, quá hạn đã có ở trên và trong sổ việc: không nhắc lại lần nữa.
        the.filter { it.kind !in setOf("han-gan", "qua-han") }.forEach { ra += UngVien("nao|${it.id}", "nao-${it.kind}", 50, it.title, it.body, listOf(it.id)) }
        return ra
    }

    /** Chỉ lên tiếng khi máy thật sự sắp đầy: dưới 3 GB hoặc dưới 4% dung lượng. */
    fun donMay(trong: Long, tong: Long, nay: LocalDate): UngVien? {
        if (tong <= 0 || (trong >= 3_000_000_000L && trong * 100 >= tong * 4)) return null
        return UngVien("don-may|$nay", "don-may", 60, "Mở chỗ dọn bộ nhớ của máy", "Máy chỉ còn ${"%.1f".format(java.util.Locale.US, trong / 1e9).replace('.', ',')} GB trống, chụp ảnh và ghi âm dễ bị dừng giữa chừng.")
    }

    fun chon(ds: List<UngVien>, tat: Set<String>, hoan: Map<String, Long>, bayGio: Long): UngVien? =
        ds.filter { it.loai !in tat && (hoan[it.khoa] ?: 0L) <= bayGio }.maxByOrNull { it.diem }

    const val HOAN_MS = 3 * 3600_000L
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_de_xuat", Context.MODE_PRIVATE)
    fun loaiTat(c: Context): Set<String> = prefs(c).getStringSet("tat", null)?.toSet().orEmpty()
    fun datTat(c: Context, loai: String, tat: Boolean) = prefs(c).edit().putStringSet("tat", if (tat) loaiTat(c) + loai else loaiTat(c) - loai).apply()
    fun hoan(c: Context): Map<String, Long> = runCatching { JSONObject(prefs(c).getString("hoan", "{}")!!).let { j -> j.keys().asSequence().associateWith { j.getLong(it) } } }.getOrDefault(emptyMap())
    fun deSau(c: Context, khoa: String, den: Long) {
        val bayGio = System.currentTimeMillis()
        prefs(c).edit().putString("hoan", JSONObject((hoan(c).filterValues { it > bayGio } + (khoa to den)) as Map<*, *>).toString()).apply()
    }
}
