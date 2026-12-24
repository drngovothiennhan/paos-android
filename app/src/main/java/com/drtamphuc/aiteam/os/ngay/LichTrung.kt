package com.drtamphuc.aiteam.os.ngay

import org.json.JSONArray
import org.json.JSONObject

/**
 * U02 · Lịch trùng giờ: đọc cặp lịch hẹn chồng giờ do máy chủ tính (Lịch nhắc + Sổ cam kết có giờ).
 * Nhận cả hai dạng: `GET /api/lich/xung-dot` (a/b là đối tượng đủ giờ kết thúc) và `xungDot` trong `/api/today`
 * (a/b là tên, gioA/gioB, nguonA/nguonB). Chỉ đọc, không đổi lịch; phương án là đề xuất để Sếp chọn.
 */
object LichTrung {
    data class Hen(val tieuDe: String, val batDau: String, val ketThuc: String, val nguon: String)
    data class XungDot(val a: Hen, val b: Hen, val phutTrung: Int, val phuongAn: List<String>)

    const val GOI_Y_MAC_DINH = "Chọn giữ một việc, dời việc kia sang giờ trống hoặc nhờ người dự thay."

    /** Việc nền tự động của hệ thống PAOS — không bao giờ là lịch hẹn cá nhân, không bao giờ báo trùng giờ. */
    private val HE_THONG_RE = Regex(
        "kiểm tra mail|kiem tra mail|check\\s*mail|mail_check|tai-khoan\\.js|gom thông báo|gom thong bao|thong-bao-mxh|bản tin (?:buổi )?sáng|uống nước|nghỉ mắt|điểm danh đội ai|kiểm tra máy chủ|kiểm tra hệ thống|node\\s+\\.\\./tools/|\\bn8n\\b|\\bcron\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Loại bỏ mọi câu lệnh CLI nội bộ (node ../tools/tai-khoan.js, đọc bo-nho/...) khỏi chữ hiển thị cho người dùng. */
    fun lamSach(s: String): String = s
        .replace(Regex("\\(\\s*(?:node|python|bash|sh|curl|đọc|doc)\\s+[^)]*(?:tools/|bo-nho/|tai-khoan\\.js|thong-bao-mxh\\.json|\\.js\\b|\\.py\\b|\\.json\\b)[^)]*\\)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("`[^`]*(?:tools/|bo-nho/|tai-khoan\\.js|thong-bao-mxh\\.json)[^`]*`", RegexOption.IGNORE_CASE), "")
        // Thông báo cũ bị máy chủ cắt giữa lệnh: "(node ../tools/tai-kh" không có dấu đóng ngoặc.
        .replace(Regex("\\(\\s*(?:node|python3?|bash)\\s[^)]*$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\bnode\\s+(?:\\.\\./)?tools/[^\\s,;)]+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*[(\\[`]?\\bck(?=[a-z0-9]*\\d)[a-z0-9]{8,}\\b[)\\]`]?"), "")
        // Nhãn lệnh nội bộ ("@@LICH kind viec …") không phải chữ cho người đọc.
        .replace(Regex("@@[A-Z_]+(?:\\s+kind\\s+\\S+)?"), "")
        .replace(Regex("\\s{2,}"), " ")
        // Bỏ lệnh giữa câu để lại " ." hay " ," trơ trọi.
        .replace(Regex("\\s+([.,;:])(?=\\s|$)"), "$1")
        .trim()

    /** Tên để hiện cho một việc: câu người dùng gõ, không phải dòng "📎 tên tệp" đứng đầu. Chỉ gửi tệp thì mới lấy tên tệp. */
    fun tenViec(lenh: String): String {
        // Câu tra cứu trong giờ học có phần dặn máy ở đầu: người dùng chỉ cần thấy mình đã hỏi gì.
        val dong = lenh.replace(Regex("^\\[Tra cứu nhanh khi học[^\\]]*\\]\\s*"), "Tra cứu: ").lines().map { it.trim() }.filter { it.isNotBlank() }
        val cau = dong.firstOrNull { !it.startsWith("📎") }
        return lamSach(cau?.replaceFirstChar { it.uppercase() } ?: dong.firstOrNull()?.removePrefix("📎")?.trim().orEmpty())
    }

    fun laViecHeThong(tieuDe: String): Boolean = HE_THONG_RE.containsMatchIn(tieuDe)

    fun khoa(x: XungDot): String =
        listOf(x.a.batDau + "|" + x.a.tieuDe, x.b.batDau + "|" + x.b.tieuDe).sorted().joinToString("#")

    private fun JSONObject.chu(k: String) = optString(k).takeUnless { it == "null" }.orEmpty().trim()

    private fun hen(o: JSONObject) = Hen(lamSach(o.chu("tieuDe")), o.chu("batDau"), o.chu("ketThuc"), o.chu("nguon"))

    private fun phuongAn(o: JSONObject): List<String> {
        val a = o.optJSONArray("phuongAn") ?: return lamSach(o.chu("phuongAn")).takeIf { it.isNotBlank() }?.let { listOf(it) }.orEmpty()
        return (0 until a.length()).map { lamSach(a.optString(it).trim()) }.filter { it.isNotBlank() && it != "null" }
    }

    /** Một mục xung đột; loại ngay nếu một trong hai là việc nền hệ thống PAOS hoặc thiếu tên. */
    fun docMuc(o: JSONObject?): XungDot? {
        if (o == null) return null
        val (rawA, rawB) = if (o.optJSONObject("a") != null && o.optJSONObject("b") != null) {
            o.getJSONObject("a").chu("tieuDe") to o.getJSONObject("b").chu("tieuDe")
        } else {
            o.chu("a") to o.chu("b")
        }
        if (laViecHeThong(rawA) || laViecHeThong(rawB)) return null
        val (a, b) = if (o.optJSONObject("a") != null && o.optJSONObject("b") != null) hen(o.getJSONObject("a")) to hen(o.getJSONObject("b"))
        else Hen(lamSach(o.chu("a")), o.chu("gioA"), o.chu("ketThucA"), o.chu("nguonA")) to Hen(lamSach(o.chu("b")), o.chu("gioB"), o.chu("ketThucB"), o.chu("nguonB"))
        if (a.tieuDe.isBlank() || b.tieuDe.isBlank()) return null
        return XungDot(a, b, o.optInt("phutTrung", 0).coerceAtLeast(0), phuongAn(o))
    }

    /** Danh sách xung đột trong phản hồi máy chủ (khoá `xungDot`) hoặc mảng trần. Cặp lặp lại chỉ giữ một. */
    fun doc(j: Any?): List<XungDot> {
        val a: JSONArray = when (j) {
            is JSONArray -> j
            is JSONObject -> j.optJSONArray("xungDot") ?: return emptyList()
            is String -> runCatching { if (j.trimStart().startsWith("[")) JSONArray(j) else JSONObject(j).optJSONArray("xungDot") }.getOrNull() ?: return emptyList()
            else -> return emptyList()
        }
        val thay = HashSet<String>()
        return (0 until a.length()).mapNotNull { docMuc(a.optJSONObject(it)) }.filter { x ->
            val k = listOf(x.a.batDau + "|" + x.a.tieuDe, x.b.batDau + "|" + x.b.tieuDe).sorted().joinToString("#")
            thay.add(k)
        }
    }

    /** "08:00–09:00 · Họp giao ban (Lịch nhắc)". */
    fun dong(h: Hen): String {
        val gio = h.batDau + if (h.ketThuc.isNotBlank()) "–" + h.ketThuc else ""
        return listOf(gio, h.tieuDe).filter { it.isNotBlank() }.joinToString(" · ") + if (h.nguon.isNotBlank()) " (${h.nguon})" else ""
    }

    /** Dòng tóm tắt cặp trùng: nêu đúng hai việc và số phút chồng nhau nếu máy chủ có báo. */
    fun tomTat(x: XungDot): String =
        "\"${x.a.tieuDe}\" trùng giờ với \"${x.b.tieuDe}\"" + if (x.phutTrung > 0) " (chồng ${x.phutTrung} phút)" else ""

    /** Gợi ý đầu tiên của máy chủ; không có thì dùng câu chung, không bịa giờ. */
    fun goiY(x: XungDot): String = x.phuongAn.firstOrNull() ?: GOI_Y_MAC_DINH
}
