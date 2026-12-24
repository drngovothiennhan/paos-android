package com.drtamphuc.aiteam.os.congdong

import android.app.ActivityManager
import android.content.Context
import com.drtamphuc.aiteam.os.brain.HatNao
import com.drtamphuc.aiteam.os.brain.PaosKho
import com.drtamphuc.aiteam.WidgetApiClient
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Kho gói AI / Chợ kỹ năng miễn phí: danh mục công khai (chuẩn "paos-cho/1") do máy chủ phát từ kho kỹ năng đã qua bộ kiểm.
 * Không cần đăng nhập. Chỉ nạp khi mã sha256 khớp. Phần đọc/kiểm là Kotlin thuần để kiểm thử.
 */
object ChoKyNang {
    const val CHUAN = "paos-cho/1"
    const val MAX_BYTE = 4 * 1024 * 1024
    const val DUONG_DAN = "/cho-ky-nang/"

    data class Muc(
        val id: String, val ten: String, val moTa: String, val tacGia: String, val phienBan: String, val giayPhep: String,
        val soHat: Int, val soKyNang: Int, val kichThuoc: Long, val nhom: List<String>, val congCu: List<String>,
        val yKhoa: Boolean, val yKhoaCanhBao: String, val tep: String, val sha256: String, val canhBao: List<String>,
        val nganh: String = "", val soBai: Int = 0, val capNhat: String = "",
    )

    enum class TrangThai { CHUA_CAI, DA_CAI, CO_BAN_MOI }

    private val ID = Regex("[a-z0-9-]{1,48}")
    private val SHA = Regex("[0-9a-fA-F]{64}")

    /** Mục sai dạng (id lạ, đường dẫn ra ngoài, mã băm hỏng) bị bỏ, mục đúng vẫn giữ. */
    fun docDanhMuc(text: String): List<Muc> {
        val j = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        if (j.optString("chuan") != CHUAN) return emptyList()
        val a = j.optJSONArray("goi") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val id = o.optString("id")
            if (!ID.matches(id) || o.optString("tep") != "goi/$id.paos" || !SHA.matches(o.optString("sha256")) || o.optString("phienBan").isBlank()) return@mapNotNull null
            fun ds(k: String) = o.optJSONArray(k)?.let { x -> (0 until x.length()).map { x.optString(it) } }.orEmpty()
            val yk = o.optJSONObject("yKhoa")
            Muc(id, o.optString("ten", id), o.optString("moTa"), o.optString("tacGia"), o.optString("phienBan"), o.optString("giayPhep"),
                o.optInt("soHat"), o.optInt("soKyNang"), o.optLong("kichThuoc"), ds("nhom"), ds("congCu"), yk != null, yk?.optString("canhBao").orEmpty(),
                o.optString("tep"), o.optString("sha256").lowercase(), ds("canhBao"),
                o.optString("nganh"), o.optInt("soBai"), o.optString("capNhat"))
        }
    }

    fun trangThai(m: Muc, daCai: Map<String, String>): TrangThai = when (daCai[m.id]) {
        null -> TrangThai.CHUA_CAI
        m.phienBan -> TrangThai.DA_CAI
        else -> TrangThai.CO_BAN_MOI
    }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Null nếu gói tải về đúng như danh mục khai; ngược lại là lý do. */
    fun xacMinh(m: Muc, b: ByteArray): String? = when {
        b.size > MAX_BYTE -> "Gói quá lớn"
        m.kichThuoc > 0 && b.size.toLong() != m.kichThuoc -> "Gói sai dung lượng so với danh mục"
        !sha(b).equals(m.sha256, ignoreCase = true) -> "Sai mã băm — gói bị hỏng hoặc bị sửa, không nạp"
        else -> null
    }

    private fun lay(c: Context, duong: String, toiDa: Int): ByteArray? = runCatching {
        val cn = URL(WidgetApiClient.getOrigin(c.applicationContext) + duong).openConnection() as HttpURLConnection
        cn.connectTimeout = 10_000; cn.readTimeout = 20_000
        if (cn.responseCode != 200) return@runCatching null
        val out = ByteArrayOutputStream()
        cn.inputStream.use { i -> val buf = ByteArray(8192); while (true) { val n = i.read(buf); if (n < 0) break; out.write(buf, 0, n); if (out.size() > toiDa) return@runCatching null } }
        out.toByteArray()
    }.getOrNull()

    /** Gọi từ luồng nền. Null khi không tải được. */
    fun taiDanhMuc(c: Context): List<Muc>? = lay(c, DUONG_DAN + "index.json", 1024 * 1024)?.toString(Charsets.UTF_8)?.let(::docDanhMuc)

    fun daCai(c: Context): Map<String, String> = PaosKho.danhSach(c.applicationContext).associate { it.id to it.phienBan }

    private fun so(c: Context) = c.applicationContext.getSharedPreferences("paos_y_khoa", Context.MODE_PRIVATE)
    fun tuCapNhat(c: Context) = so(c).getBoolean("tu", true)
    fun datTuCapNhat(c: Context, b: Boolean) = so(c).edit().putBoolean("tu", b).apply()

    /** Môn Y khoa đã cài mà kho có bản mới. */
    fun canCapNhat(ds: List<Muc>, daCai: Map<String, String>) = ds.filter { it.id.startsWith("mon-") && trangThai(it, daCai) == TrangThai.CO_BAN_MOI }

    /** Chạy nền mỗi nửa ngày: chỉ môn người dùng đã cài, gói nhỏ, mã kiểm khớp mới nạp. */
    fun tuCapNhatMon(c: Context, nay: Long = System.currentTimeMillis()) {
        val cai = daCai(c)
        if (!tuCapNhat(c) || cai.keys.none { it.startsWith("mon-") } || nay - so(c).getLong("luc", 0) in 0..12 * 3_600_000L) return
        val ds = taiDanhMuc(c) ?: return
        so(c).edit().putLong("luc", nay).apply()
        canCapNhat(ds, cai).forEach { cai(c, it) }
    }

    /** Gọi từ luồng nền. Trả thông báo kết quả cho người dùng. */
    fun cai(c: Context, m: Muc): String {
        val app = c.applicationContext
        val b = lay(app, DUONG_DAN + m.tep, MAX_BYTE) ?: return "Không tải được gói. Kiểm tra mạng rồi thử lại."
        xacMinh(m, b)?.let { return "Không nạp: $it" }
        val ram = (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).let { am -> ActivityManager.MemoryInfo().also(am::getMemoryInfo).totalMem }
        return PaosKho.nap(app, b, HatNao.capMay(ram).hat)
    }
}
