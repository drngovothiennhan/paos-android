package com.drtamphuc.aiteam.os.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Sổ ghi mỗi lần PAOS gửi nội dung ra khỏi máy: lúc nào, gửi đi đâu, để làm gì, bao nhiêu chữ.
 * Không ghi lại nội dung và không gửi sổ này đi đâu. Người dùng xem, xuất hoặc xoá trong Cài đặt.
 */
object NhatKyGui {
    data class Dong(val luc: Long, val noi: String, val viec: String, val byte: Long)
    data class Gop(val noi: String, val viec: String, val lan: Int, val byte: Long, val cuoi: Long)

    private const val TOI_DA = 1500
    @Volatile private var app: Context? = null
    private var dem = 0

    fun khoiTao(c: Context) { app = c.applicationContext }
    private fun tep(c: Context) = File(c.filesDir, "nhat-ky-gui.jsonl")

    /** Không bao giờ làm hỏng lượt gửi: ghi lỗi thì bỏ qua. */
    fun ghi(noi: String, viec: String, byte: Long) {
        val c = app ?: return
        runCatching { synchronized(this) {
            val f = tep(c)
            f.appendText(JSONObject().put("t", System.currentTimeMillis()).put("n", noi).put("v", viec).put("b", byte).toString() + "\n")
            if (++dem % 100 == 1) f.readLines().let { if (it.size > TOI_DA) f.writeText(it.takeLast(TOI_DA - 200).joinToString("\n", postfix = "\n")) }
        } }
    }

    fun doc(c: Context): List<Dong> = synchronized(this) { runCatching { tep(c).readLines() }.getOrDefault(emptyList()) }
        .mapNotNull { runCatching { JSONObject(it).let { o -> Dong(o.getLong("t"), o.getString("n"), o.getString("v"), o.getLong("b")) } }.getOrNull() }

    fun xoa(c: Context) { synchronized(this) { tep(c).delete() } }

    fun gop(ds: List<Dong>): List<Gop> = ds.groupBy { it.noi to it.viec }
        .map { (k, v) -> Gop(k.first, k.second, v.size, v.sumOf { it.byte }, v.maxOf { it.luc }) }.sortedWith(compareBy<Gop> { it.noi }.thenByDescending { it.cuoi })

    fun co(b: Long) = if (b < 1024) "dưới 1 KB" else if (b < 1024 * 1024) "${b / 1024} KB" else "${"%.1f".format(b / 1048576.0).replace('.', ',')} MB"
    fun gio(luc: Long, nay: LocalDate = LocalDate.now()): String = Instant.ofEpochMilli(luc).atZone(ZoneId.systemDefault()).let { z ->
        "%02d:%02d".format(z.hour, z.minute) + if (z.toLocalDate() == nay) " hôm nay" else " ngày ${z.dayOfMonth}/${z.monthValue}" }

    fun banXuat(ds: List<Dong>): String = "Báo cáo dữ liệu PAOS đã gửi khỏi máy\nLập lúc ${gio(System.currentTimeMillis())}. Sổ chỉ ghi nơi nhận, mục đích và dung lượng, không ghi nội dung.\n\n" +
        if (ds.isEmpty()) "Chưa gửi gì." else ds.sortedByDescending { it.luc }.joinToString("\n") { "${gio(it.luc)}: ${it.noi}, ${it.viec.lowercase()}, ${co(it.byte)}" }

    /** Đường gọi máy chủ đổi thành lời người dùng hiểu. Null khi chỉ là lệnh điều khiển, không mang nội dung. */
    fun viecCua(duong: String): String? {
        val p = duong.substringBefore('?')
        fun la(vararg d: String) = d.any { p == it || p.startsWith("$it/") }
        return when {
            la("/api/jobs/approve", "/api/jobs/cancel", "/api/jobs/tam-dung", "/api/hop-online/dung", "/api/team/reset", "/api/tri-thuc/xoa-lich-su", "/api/ghi-chu/xoa", "/api/pc") -> null
            la("/api/jobs") -> "Lời nhắn cho Trợ lý"
            la("/api/hieu-anh") -> "Hỏi về ảnh hoặc điều đã lưu"
            la("/api/ocr-anh") -> "Ảnh cần đọc chữ"
            la("/api/doc-giong") -> "Chữ cần đọc thành tiếng"
            la("/api/upload", "/api/tep") -> "Tệp đính kèm"
            la("/api/tri-thuc") -> "Tài liệu đưa vào Kho"
            la("/api/van-phong") -> "Tài liệu văn phòng"
            la("/api/ghi-chu", "/api/buoi-hoc", "/api/hop-online") -> "Ghi chú, ghi âm buổi học và họp"
            la("/api/cam-ket", "/api/schedules", "/api/so-thich", "/api/memory", "/api/nao", "/api/paos/thoi-quen", "/api/tro-ly") -> "Đồng bộ việc, lịch và trí nhớ"
            la("/api/wellness") -> "Số liệu sức khoẻ"
            la("/api/paos/loi", "/api/app/loi") -> "Báo lỗi ứng dụng"
            la("/api/studio") -> "Nội dung làm video"
            else -> "Đồng bộ với máy chủ"
        }
    }
}
