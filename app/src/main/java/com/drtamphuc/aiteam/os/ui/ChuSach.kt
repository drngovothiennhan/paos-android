package com.drtamphuc.aiteam.os.ui

import java.time.LocalDate

/** Làm sạch chữ trước khi hiện cho người dùng: không đường dẫn, không tên tệp máy, không ngày kiểu 2026-12-25. */
object ChuSach {
    private val NGAY = Regex("""(?<![\w/.\-])(20\d\d)-(\d\d)-(\d\d)(?![\w/\-]|\.\w)""")
    private val TEP = Regex("""\S+/\S*|\S+\.(?:txt|md|docx?|xlsx?|pptx?|pdf|json|js|py|csv|html?)\b""", RegexOption.IGNORE_CASE)
    private val GIO = Regex("""\d{1,2}[:h]\d\d""")

    /** "Hạn 2026-12-25" thành "Hạn 25/12"; khác năm hiện tại thì ghi cả năm. Ngày nằm trong tên tệp giữ nguyên. */
    fun ngay(s: String, nay: Int = LocalDate.now().year): String =
        NGAY.replace(s) { m -> val (n, t, d) = m.destructured; if (n.toInt() == nay) "$d/$t" else "$d/$t/$n" }

    /** Câu trả lời mở đầu bằng đúng câu hỏi thì bỏ dòng đó, khỏi hiện hai lần. */
    fun boLap(cau: String, tra: String): String {
        val dong = tra.trimStart().lineSequence().firstOrNull() ?: return tra
        fun gon(x: String) = x.trim().trim('*', '#', ' ', ':').replace(Regex("\\s+"), " ")
        if (gon(cau).isEmpty() || gon(dong) != gon(cau)) return tra
        return tra.trimStart().removePrefix(dong).trimStart().ifBlank { tra }
    }

    private val DAU_HIEU = arrayOf("ketqua/", "uploads/", "bo-nho/", "tools/", "node ", "[PAOS ", ".js", "tam-", "20")
    private val DUONG = Regex("""(?:(?:\.\./|workspace/)*(?:ketqua|uploads))/(?:[^\s/`"'()\[\]]+/)*([^\s/`"'()\[\]]+\.[A-Za-z0-9]{1,5})""")
    private val NHAN_MAY = Regex("""^\[PAOS [^\]]*]\s*""")
    private val LENH = Regex("""\b(?:node|python3?)\s+(?:\.\./)?[\w./-]+\.(?:js|py)\b[^\s,;)]*|\(?(?:đọc\s+)?(?:\.\./)?(?:bo-nho|tools)/[\w./-]+\)?""")

    /**
     * Cửa lọc chung: hàm Text của PAOS gọi trước khi vẽ, nên màn nào cũng sạch mà không phải nhớ vá từng màn.
     * Đường dẫn chỉ còn tên tệp, bỏ lệnh máy và nhãn máy, ngày viết kiểu người. Không đổi thì trả đúng đối tượng cũ.
     */
    fun hien(s: String): String {
        if (s.length < 5 || DAU_HIEU.none { it in s }) return s
        return ngay(LENH.replace(DUONG.replace(NHAN_MAY.replace(s, ""), "$1"), ""))
    }

    private fun laTep(d: String) = TEP.matches(d.trim()) || d.trim().startsWith("ketqua/")

    /** Các dòng của một mục chuẩn bị: bỏ dòng chỉ nói về hệ thống, giữ dòng người dùng cần làm hay cần biết. */
    fun buoc(tieuDe: String, ds: List<String>): List<String> = ds.mapNotNull { b ->
        val dong = b.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val coTep = dong.any(::laTep)
        val con = dong.filterNot(::laTep)
        val s = con.joinToString("\n")
        when {
            s.isEmpty() || s.startsWith("Chưa thấy việc tương ứng") || s.startsWith("Chưa tìm thấy việc") -> null
            coTep && s.endsWith("đối chiếu") -> null
            s.startsWith("Hôm nay · ") && GIO.containsMatchIn(tieuDe) -> null
            else -> ngay(s.replace("Sổ cam kết · ", "Việc liên quan: "))
        }
    }

    /** Câu đưa vào ô chat: bỏ phần liệt kê đường dẫn tệp, máy chủ tự tìm lại được. */
    fun cauNho(s: String): String = s.replace(Regex("""\s*Tài liệu có sẵn: [^\n]*?\.(?:txt|md|docx?|xlsx?|pptx?|pdf|json)(?=\.|\s|$)(?:;[^\n]*?\.(?:txt|md|docx?|xlsx?|pptx?|pdf|json)(?=\.|\s|$))*\.?""", RegexOption.IGNORE_CASE), "").trim()
}
