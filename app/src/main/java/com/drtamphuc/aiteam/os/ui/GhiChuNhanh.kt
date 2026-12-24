package com.drtamphuc.aiteam.os.ui

/** Phân loại, thẻ và việc cần làm trong ghi chú (thuần, không phụ thuộc giao diện, có test). */
object GhiChuNhanh {
    enum class Loai(val ten: String) { TAT_CA("Tất cả"), HOP_ONLINE("Họp online"), BUOI_HOC("Buổi học"), HOP("Họp khác"), GHI("Ghi chú") }

    fun loai(text: String): Loai {
        val dau = text.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ').orEmpty()
        return when {
            dau.startsWith("Biên bản họp online:") -> Loai.HOP_ONLINE
            dau.startsWith("Họp: Cuộc họp") || dau.startsWith("Họp: Buổi học") || dau.startsWith("Cuộc họp") || dau.startsWith("Buổi học") -> Loai.BUOI_HOC
            dau.startsWith("Họp:") -> Loai.HOP
            else -> Loai.GHI
        }
    }

    private val THE = Regex("(?<![\\p{L}\\p{N}/#])#([\\p{L}\\p{N}_-]{2,30})")
    /** Thẻ #chủ-đề trong ghi chú (bỏ tiêu đề Markdown vì chúng bắt đầu bằng "# "). */
    fun the(text: String): List<String> = THE.findAll(text).map { it.groupValues[1].lowercase() }.distinct().toList()

    /** Xóa đúng một thẻ # khỏi nội dung; không đụng tiêu đề Markdown hoặc các thẻ cùng dòng khác. */
    fun xoaThe(text: String, tag: String): String {
        val t = tag.trim().removePrefix("#")
        if (t.isBlank()) return text
        val r = Regex("(?<![\\p{L}\\p{N}/#])#${Regex.escape(t)}(?![\\p{L}\\p{N}_-])", RegexOption.IGNORE_CASE)
        return text.replace(r, "")
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("[ \\t]+([,.;:!?])"), "$1")
            .replace(Regex(" *\\n *\\n *(?:\\n *)+"), "\n\n")
            .trimEnd()
    }

    /** Việc cần làm: dòng "- [ ] ..." chưa xong. */
    fun viec(text: String): List<String> = text.lines().mapNotNull { l ->
        Regex("^\\s*[-*] \\[ \\]\\s+(.+)$").find(l)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    /** Đánh dấu một việc đã chuyển sang Việc cần làm: "- [ ] x" → "- [x] x". */
    fun danhDauDaChuyen(text: String, viec: String): String =
        text.lines().joinToString("\n") { l -> if (Regex("^\\s*[-*] \\[ \\]\\s+" + Regex.escape(viec) + "\\s*$").matches(l)) l.replaceFirst("[ ]", "[x]") else l }

    private val THONG_SO = Regex("^\\s*[-*•]?\\s*\\**(?:Thời gian|Nền tảng|Liên kết|Âm thanh|Dài|Người ghi đã xác nhận)\\b.*$", RegexOption.IGNORE_CASE)
    /** Chữ cho thẻ xem trước: nội dung đọc được, không có thông số bản ghi, đường dẫn tệp hay liên kết dài. Ghi chú gốc không đổi. */
    fun xemTruoc(text: String): String {
        if (!text.contains("http") && !text.contains("](") && !text.contains("Âm thanh")) return text
        val sach = text.lines().filterNot { THONG_SO.containsMatchIn(it) }.joinToString("\n") { d ->
            d.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)"), "$1").replace(Regex("https?://\\S+"), "").replace(Regex("^_(.*)_$"), "$1").trimEnd() }.replace(Regex("(?m)^-{3,}$"), "").replace(Regex("\n{3,}"), "\n\n").trim()
        return sach.ifBlank { text }
    }

    /** Tách phần dài (lời chép) để thu gọn khi đọc. */
    fun tachLoiChep(text: String): Pair<String, String?> {
        val i = listOf("\n## Lời chép", "\n## Toàn văn lời chép").map { text.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: -1
        if (i < 0) return text to null
        val sau = text.substring(i + 1)
        val j = sau.indexOf("\n## ", 3)
        val loi = if (j < 0) sau else sau.substring(0, j)
        val con = text.substring(0, i) + (if (j < 0) "" else sau.substring(j))
        return con to loi.substringAfter('\n').trim()
    }

    /** Ghép ghi nhanh: dòng đầu thành tiêu đề, còn lại thành nội dung. */
    fun taoGhiNhanh(chu: String): String {
        val t = chu.trim()
        val dau = t.lineSequence().first().take(80)
        val con = t.substringAfter('\n', "").trim()
        return "# $dau" + if (con.isNotEmpty()) "\n\n$con" else if (t.length > 80) "\n\n$t" else ""
    }

    const val LOI_BOC_TACH = """Bóc tách ghi chú dưới đây cho người dùng ôn lại và làm tiếp. Chỉ dựa vào nội dung ghi chú, không thêm kiến thức ngoài, không bịa số liệu/liều lượng.
Trả về đúng Markdown sau; mục nào không có nội dung thì BỎ HẲN, không ghi "không có":
## AI bóc tách
### Ý lõi
(tối đa 5 gạch đầu dòng, mỗi ý ≤ 25 chữ)
### Thẻ
(3–6 thẻ dạng #tu-khoa, không dấu cách, viết thường)
### Việc cần làm
(chỉ việc có thật trong ghi chú, mỗi dòng dạng "- [ ] việc", có hạn thì ghi kèm)

=== GHI CHÚ ==="""

    /** Thay phần "## AI bóc tách" cũ (nếu có) bằng bản mới, đặt trước "## Lời chép". */
    fun ganBocTach(text: String, moi: String): String {
        val bo = text.replace(Regex("\n*## AI bóc tách[\\s\\S]*?(?=\n## (?!#)|$)"), "").trimEnd()
        val gon = moi.trim()
        val i = bo.indexOf("\n## Lời chép")
        return if (i < 0) "$bo\n\n$gon\n" else bo.substring(0, i).trimEnd() + "\n\n" + gon + "\n" + bo.substring(i)
    }
}
