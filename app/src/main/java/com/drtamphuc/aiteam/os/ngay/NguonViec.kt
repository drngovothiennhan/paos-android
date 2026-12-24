package com.drtamphuc.aiteam.os.ngay

import org.json.JSONArray
import org.json.JSONObject

/**
 * C04 · Việc/cam kết PAOS rút từ thư, tin nhắn, ghi chú: luôn kèm đoạn nguồn nguyên văn và ghi "chưa nêu"
 * khi nguồn không nêu hạn hoặc người giao (máy chủ không đoán). Phần thuần để kiểm thử; giao diện ở ui/TheViecPhatHien.kt.
 */
object NguonViec {
    const val CHUA_NEU = "chưa nêu"

    data class Muc(
        val id: String, val viec: String, val han: String, val hanChuaNeu: Boolean,
        val nguoi: String, val kenh: String, val tu: String, val trich: String, val tuDong: Boolean,
        val loai: String = "khac", val chuanBi: String = "",
    )

    private fun JSONObject.chu(k: String) = optString(k).takeUnless { it == "null" }.orEmpty().trim()

    fun docMuc(o: JSONObject?): Muc? {
        if (o == null) return null
        val viec = o.chu("viec").ifBlank { o.chu("title") }
        if (viec.isBlank()) return null
        val han = o.chu("han")
        val trich = o.chu("trich")
        return Muc(
            id = o.chu("id"), viec = viec, han = if (han == CHUA_NEU) "" else han,
            hanChuaNeu = o.optBoolean("hanChuaNeu") || han == CHUA_NEU,
            nguoi = o.chu("nguoi"), kenh = o.chu("kenh"), tu = o.chu("tu"), trich = trich,
            tuDong = o.chu("nguon") == "tu-dong" || trich.isNotBlank() || o.optBoolean("hanChuaNeu"),
            loai = o.chu("loai").ifBlank { "khac" }, chuanBi = o.chu("chuanBi"),
        )
    }

    fun docDs(a: JSONArray?): List<Muc> = (0 until (a?.length() ?: 0)).mapNotNull { docMuc(a?.optJSONObject(it)) }

    /** Mục PAOS tự phát hiện, đang chờ Sếp bấm Đúng/Bỏ qua: `camKet.phatHien` trong `/api/today`. */
    fun phatHien(today: JSONObject?): List<Muc> = docDs(today?.optJSONObject("camKet")?.optJSONArray("phatHien"))

    /** "2026-12-22 08:00" → "22/12/2026 08:00"; trống hoặc cờ chưa nêu → "chưa nêu". */
    fun hanHienThi(m: Muc): String {
        if (m.hanChuaNeu || m.han.isBlank()) return CHUA_NEU
        val r = Regex("""^(\d{4})-(\d{2})-(\d{2})(?:[ T](\d{2}:\d{2}))?$""").find(m.han) ?: return m.han
        val (y, mo, d, gio) = r.destructured
        return "$d/$mo/$y" + if (gio.isNotBlank()) " $gio" else ""
    }

    fun nguoiHienThi(m: Muc): String = m.nguoi.takeUnless { it.isBlank() || it.equals(CHUA_NEU, ignoreCase = true) } ?: CHUA_NEU

    /** Đoạn nguồn: máy chủ đã kèm "[kênh · người gửi] “câu nguyên văn”"; thiếu câu thì vẫn nêu kênh/người gửi. */
    fun nguonHienThi(m: Muc): String {
        if (m.trich.isNotBlank()) return m.trich
        val dau = listOf(m.kenh, m.tu).filter { it.isNotBlank() }.joinToString(" · ")
        return if (dau.isBlank()) "" else "[$dau]"
    }

    /** Một dòng cho danh sách: "Hạn: … · Người giao: …" (chỉ với việc rút tự động; việc Sếp tự thêm không cần). */
    fun dongHan(m: Muc): String = "Hạn: ${hanHienThi(m)} · Người giao: ${nguoiHienThi(m)}"

    /** Phần PAOS làm giúp được cho từng loại việc: (nhãn nút, câu đặt sẵn). Chi phí thì chỉ nhắc, không đụng tới tiền. */
    fun lamGiup(m: Muc): Pair<String, String>? {
        val han = if (m.hanChuaNeu || m.han.isBlank()) "" else ", hạn ${hanHienThi(m)}"
        val ai = nguoiHienThi(m).takeIf { it != CHUA_NEU }
        val them = if (m.chuanBi.isBlank()) "" else " Cần có: ${m.chuanBi}."
        return when (m.loai) {
            "bao-cao" -> "Soạn khung giúp" to "Soạn khung báo cáo cho việc: ${m.viec}$han.$them Chỗ nào thiếu số liệu thì để trống và hỏi tôi."
            "ke-hoach" -> "Soạn khung giúp" to "Soạn khung kế hoạch cho việc: ${m.viec}$han.$them Chỗ nào chưa rõ thì để trống và hỏi tôi."
            "hop" -> "Chuẩn bị giúp" to "Giúp tôi chuẩn bị cho: ${m.viec}$han.$them Nêu những điều cần mang, cần hỏi và ý chính nên phát biểu."
            "goi", "tham-hoi" -> "Soạn lời nhắn" to "Soạn giúp vài câu nhắn chân tình${ai?.let { " gửi $it" }.orEmpty()} cho việc: ${m.viec}."
            else -> null
        }
    }

    /** Ghép dòng "Đang theo dõi" với mục Sổ cam kết cùng tên (máy chủ chưa trả mã gốc trong danh sách theo dõi). */
    fun khop(tieuDe: String, ds: List<Muc>): Muc? {
        val k = tieuDe.trim().lowercase()
        if (k.isEmpty()) return null
        return ds.firstOrNull { it.tuDong && it.viec.trim().lowercase() == k }
    }
}
