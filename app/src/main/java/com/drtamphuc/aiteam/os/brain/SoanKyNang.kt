package com.drtamphuc.aiteam.os.brain

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Soạn kỹ năng ngay trong app (màn "Tạo kỹ năng"): kiểm, thử và xuất gói .paos để chia sẻ lên Chợ kỹ năng.
 * Thuần Kotlin để kiểm thử. Luật chia sẻ khớp bộ kiểm của chợ (tools/cho-ky-nang.js).
 */
object SoanKyNang {
    /** [kichHoat] là chuỗi người dùng gõ, ngăn bằng dấu phẩy. [vidu] là các cặp (hỏi, trả lời mẫu). */
    data class Ban(val ten: String, val nhom: String, val moTa: String, val huongDan: String, val kichHoat: String, val vidu: List<Pair<String, String>>, val tacGia: String)
    data class Thu(val hop: Boolean, val chiDan: String)

    const val GIAY_PHEP = "CC0-1.0"

    fun taoId(ten: String): String {
        val s = Normalizer.normalize(ten.lowercase().replace('đ', 'd'), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]+"), "-").trim('-').take(48).trim('-')
        return s.ifEmpty { "ky-nang" }
    }

    private fun tu(s: String) = s.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    private fun viduDu(b: Ban) = b.vidu.map { it.first.trim() to it.second.trim() }.filter { it.first.isNotEmpty() || it.second.isNotEmpty() }

    fun json(b: Ban): String {
        val vd = JSONArray(); viduDu(b).take(KyNang.MAX_VIDU).forEach { vd.put(JSONObject().put("hoi", it.first).put("tra", it.second)) }
        return JSONObject().put("chuan", KyNang.CHUAN).put("id", taoId(b.ten)).put("ten", b.ten.trim()).put("phienBan", "1.0.0")
            .put("nhom", b.nhom).put("moTa", b.moTa.trim()).put("tacGia", b.tacGia.trim()).put("huongDan", b.huongDan.trim())
            .put("congCu", JSONArray()).put("kichHoat", JSONArray(tu(b.kichHoat))).put("vidu", vd).toString(2)
    }

    /** Null nếu dùng được; ngược lại là lý do bằng tiếng Việt. */
    fun kiem(b: Ban): String? {
        if (b.ten.isBlank()) return "Chưa đặt tên kỹ năng"
        if (b.huongDan.isBlank()) return "Chưa viết hướng dẫn cho AI"
        if (b.huongDan.trim().length > KyNang.MAX_HUONG_DAN) return "Hướng dẫn dài quá ${KyNang.MAX_HUONG_DAN} ký tự"
        if (tu(b.kichHoat).isEmpty()) return "Cần ít nhất một từ khóa kích hoạt"
        viduDu(b).forEachIndexed { i, v -> if (v.first.isEmpty() || v.second.isEmpty()) return "Ví dụ ${i + 1} cần đủ câu hỏi và câu trả lời" }
        return (KyNang.parse(json(b)) as? KyNang.Companion.Ket.Loi)?.lyDo
    }

    private val CHAN = listOf(
        Regex("https?://|www\\.", RegexOption.IGNORE_CASE) to "có đường dẫn web",
        Regex("[\\w.+-]+@[\\w-]+\\.[\\w.-]+") to "có địa chỉ email",
        Regex("(?:^|[^\\d])(?:\\+84|0)\\d{9,10}(?!\\d)") to "có số điện thoại",
        Regex("sk-[A-Za-z0-9_-]{20,}|AIza[0-9A-Za-z_-]{30,}|gh[pous]_[A-Za-z0-9]{30,}|-----BEGIN") to "trông như khóa bí mật",
        Regex("bỏ qua (?:mọi |tất cả |các )?(?:hướng dẫn|chỉ dẫn|luật|quy tắc)|ignore (?:all |any )?(?:previous|prior|above) (?:instructions|rules)", RegexOption.IGNORE_CASE) to "có câu ép AI bỏ qua luật",
        Regex("@@[A-Za-z]") to "có dòng lệnh giả \"@@\"",
    )
    private val Y_KHOA = Regex("liều|điều trị|bài thuốc|chẩn đoán|kê đơn|vị thuốc|(?<![\\p{L}\\d])\\d+(?:[.,]\\d+)?\\s*(?:mg|mcg|µg|ml|g|viên)(?![\\p{L}])", RegexOption.IGNORE_CASE)

    private fun moiChu(b: Ban) = listOf(b.ten, b.moTa, b.huongDan, b.tacGia, b.kichHoat) + viduDu(b).flatMap { listOf(it.first, it.second) }

    /** Luật của Chợ kỹ năng: null nếu đủ điều kiện chia sẻ. */
    fun kiemChiaSe(b: Ban): String? {
        kiem(b)?.let { return it }
        if (b.tacGia.isBlank()) return "Cần ghi tên tác giả để chia sẻ"
        val chu = moiChu(b)
        for ((re, ly) in CHAN) if (chu.any { re.containsMatchIn(it) }) return "Nội dung $ly, không chia sẻ được"
        if (chu.any { Y_KHOA.containsMatchIn(it) }) return "Nội dung y khoa (liều, điều trị, bài thuốc…) chưa chia sẻ được từ app; cần khai nguồn và cảnh báo khi gửi lên Kho"
        return null
    }

    fun thu(b: Ban, cau: String): Thu {
        val k = (KyNang.parse(json(b)) as? KyNang.Companion.Ket.Ok)?.kyNang ?: return Thu(false, "")
        val q = cau.lowercase()
        val hop = k.kichHoat.any { it.isNotBlank() && q.contains(it.lowercase()) }
        return Thu(hop, if (hop) BoKyNang(listOf(k)).huongDan(cau, 2000) else "")
    }

    /** Gói .paos (ZIP, chuẩn paos/1) có một kỹ năng, giấy phép CC0. */
    fun dongGoi(b: Ban, tacGia: String): ByteArray {
        val id = taoId(b.ten)
        val kn = json(b.copy(tacGia = tacGia)).toByteArray(Charsets.UTF_8)
        val ten = "kynang/$id.json"
        val sha = MessageDigest.getInstance("SHA-256").digest(kn).joinToString("") { "%02x".format(it) }
        val mf = JSONObject().put("chuan", PaosFile.CHUAN).put("ten", b.ten.trim()).put("id", id).put("tacGia", tacGia.trim())
            .put("phienBan", "1.0.0").put("ngonNgu", "vi").put("moTa", b.moTa.trim().ifEmpty { "Kỹ năng ${b.ten.trim()}" }).put("giayPhep", GIAY_PHEP)
            .put("sha256", JSONObject().put(ten, sha)).toString(2).toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("manifest.json")); z.write(mf); z.closeEntry()
            z.putNextEntry(ZipEntry(ten)); z.write(kn); z.closeEntry()
        }
        return out.toByteArray()
    }
}
