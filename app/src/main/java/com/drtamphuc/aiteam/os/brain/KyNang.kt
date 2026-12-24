package com.drtamphuc.aiteam.os.brain

import org.json.JSONArray
import org.json.JSONObject

/** Gói kỹ năng người dùng nạp (docs/paos/GOI-KY-NANG.md, paos-kynang/1). Thuần Kotlin để kiểm thử. */
data class KyNang(
    val id: String, val ten: String, val phienBan: String, val nhom: String, val moTa: String, val tacGia: String,
    val huongDan: String, val congCu: List<String>, val kichHoat: List<String>, val vidu: List<ViDu>,
) {
    /** Ví dụ: hoặc trả lời chữ ([tra]) hoặc gọi công cụ ([goi]). */
    data class ViDu(val hoi: String, val tra: String?, val goi: CongCu.Goi?)

    companion object {
        const val CHUAN = "paos-kynang/1"
        val NHOM = setOf("tu-duy", "tinh-toan", "hoc-hoi", "dieu-huong", "cong-cu")
        const val MAX_HUONG_DAN = 1200
        const val MAX_VIDU = 50
        const val MAX_BYTE = 256 * 1024

        sealed interface Ket {
            data class Ok(val kyNang: KyNang) : Ket
            data class Loi(val lyDo: String) : Ket
        }

        fun parse(text: String): Ket {
            if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTE) return Ket.Loi("Gói quá lớn (tối đa 256 KB)")
            val j = runCatching { JSONObject(text) }.getOrElse { return Ket.Loi("Không phải tệp JSON hợp lệ") }
            if (j.optString("chuan") != CHUAN) return Ket.Loi("Sai chuẩn (cần \"$CHUAN\")")
            val id = j.optString("id")
            if (!Regex("[a-z0-9-]{1,48}").matches(id)) return Ket.Loi("id chỉ gồm a-z, 0-9, gạch nối (tối đa 48)")
            val nhom = j.optString("nhom")
            if (nhom !in NHOM) return Ket.Loi("nhom phải là một trong: ${NHOM.joinToString(", ")}")
            val ten = j.optString("ten").trim()
            if (ten.isEmpty()) return Ket.Loi("Thiếu tên")
            val huongDan = j.optString("huongDan")
            if (huongDan.length > MAX_HUONG_DAN) return Ket.Loi("huongDan quá $MAX_HUONG_DAN ký tự")
            val congCu = strings(j.optJSONArray("congCu"))
            val la = congCu.firstOrNull { it !in CongCu.BAT_BUOC }
            if (la != null) return Ket.Loi("Công cụ không có trong danh mục: $la")
            val vd = mutableListOf<ViDu>()
            val arr = j.optJSONArray("vidu")
            if ((arr?.length() ?: 0) > MAX_VIDU) return Ket.Loi("Quá $MAX_VIDU ví dụ")
            for (i in 0 until (arr?.length() ?: 0)) {
                val o = arr!!.optJSONObject(i) ?: return Ket.Loi("Ví dụ ${i + 1} sai dạng")
                val hoi = o.optString("hoi").trim()
                if (hoi.isEmpty()) return Ket.Loi("Ví dụ ${i + 1} thiếu \"hoi\"")
                val tra = if (o.has("tra")) o.optString("tra") else null
                val g = o.optJSONObject("goi")
                if ((tra == null) == (g == null)) return Ket.Loi("Ví dụ ${i + 1} phải có đúng một trong \"tra\" hoặc \"goi\"")
                val goi = g?.let { x ->
                    val ts = x.optJSONObject("tham_so")
                    val m = linkedMapOf<String, String>()
                    ts?.keys()?.forEach { k -> m[k] = ts.opt(k)?.toString().orEmpty() }
                    CongCu.Goi(x.optString("cong_cu"), m)
                }
                if (goi != null) {
                    if (goi.ten !in CongCu.BAT_BUOC) return Ket.Loi("Ví dụ ${i + 1} gọi công cụ lạ: ${goi.ten}")
                    if (goi.ten !in congCu && goi.ten !in CongCu.LOI) return Ket.Loi("Ví dụ ${i + 1}: công cụ ${goi.ten} chưa khai trong congCu")
                }
                vd += ViDu(hoi, tra, goi)
            }
            return Ket.Ok(KyNang(id, ten, j.optString("phienBan", "1"), nhom, j.optString("moTa"), j.optString("tacGia"), huongDan, congCu, strings(j.optJSONArray("kichHoat")), vd))
        }

        private fun strings(a: JSONArray?): List<String> = (0 until (a?.length() ?: 0)).map { a!!.optString(it).trim() }.filter { it.isNotEmpty() }
    }
}

/** Các gói đang bật → công cụ cho phép, chỉ dẫn và ví dụ đưa vào lời nhắc. */
class BoKyNang(private val bat: List<KyNang>) {
    val congCuChoPhep: Set<String> get() = CongCu.LOI + bat.flatMap { it.congCu }

    /** Chỉ dẫn ghép từ các gói đang bật, gói hợp câu hỏi lên trước, gói gọn trong [budget] ký tự. */
    fun huongDan(cauHoi: String, budget: Int): String {
        val q = cauHoi.lowercase()
        val xep = bat.sortedByDescending { k -> if (k.kichHoat.any { it.isNotBlank() && q.contains(it.lowercase()) }) 1 else 0 }
        val out = StringBuilder()
        for (k in xep) {
            if (k.huongDan.isBlank()) continue
            val s = "[${k.ten}] ${k.huongDan.trim()}\n"
            if (out.length + s.length > budget) break
            out.append(s)
        }
        return out.toString().trim()
    }

    /** Tối đa [n] ví dụ hợp câu hỏi (theo từ khóa kích hoạt), dạng "Hỏi: … → Dòng: …" để mô hình bắt chước. */
    fun viDu(cauHoi: String, n: Int): String {
        val q = cauHoi.lowercase()
        val hop = bat.filter { k -> k.kichHoat.any { it.isNotBlank() && q.contains(it.lowercase()) } }
        return hop.flatMap { it.vidu }.take(n).joinToString("\n") { v ->
            val ra = v.tra ?: ("@@CC " + JSONObject().put("cong_cu", v.goi!!.ten).put("tham_so", JSONObject(v.goi.thamSo)).toString())
            "Hỏi: ${v.hoi}\nĐáp: $ra"
        }
    }
}
