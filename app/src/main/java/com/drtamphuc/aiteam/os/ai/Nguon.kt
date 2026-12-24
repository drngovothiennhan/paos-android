package com.drtamphuc.aiteam.os.ai

/** Gom các thẻ nguồn "[…]" nằm rải trong câu trả lời về một danh sách ở cuối cho dễ đọc. */
object Nguon {
    // Chỉ coi là nguồn khi là tên tệp hoặc tên bài dạng "Môn — Bài"; ngoặc vuông khác ([H+], [1], liên kết) giữ nguyên.
    private val THE = Regex("""[ \t]*\[([^\[\]\n]*?(?:\.(?:md|pdf|docx?|pptx?|txt|xlsx)| — )[^\[\]\n]*)](?!\()""", RegexOption.IGNORE_CASE)

    // Dòng quản lý ở đầu tệp tri thức: "Tên bài Nguồn: … | Tệp gốc: … | Từ khóa: …". Để nguyên thì AI chép lại thay vì trả lời.
    private val DONG_DAU = Regex("""(?:^|(?<=\s))Nguồn:\s[^|\n]{1,120}\|[^\n]*?(?:Từ khóa:[^\n]*?(?=\s(?:\d{1,2}\.|[IVX]+\.|#+|-|•)(?:\s|$)|\n|$)|(?=\n|$))""")

    /** Bỏ dòng quản lý khỏi đoạn tri thức; tên bài nằm ngay trước dòng đó dùng làm tên nguồn thay cho tên tệp. */
    fun sachDoan(p: Passage): Passage {
        val m = DONG_DAU.find(p.text) ?: return p
        val ten = p.text.substring(0, m.range.first).trim().trim('#', ' ').takeIf { it.length in 6..110 && '\n' !in it }
        val chu = ((if (ten == null) p.text.substring(0, m.range.first) else "") + p.text.substring(m.range.last + 1)).trim()
        return p.copy(src = if (ten == null) p.src else if (" — " in ten) ten else "Tài liệu — $ten", text = chu)
    }
    private fun tenHien(s: String) = if (s.endsWith(".md", true)) s.dropLast(3).replace(Regex("[-_]+"), " ").trim() else s

    fun gom(traLoi: String): String {
        val nguon = LinkedHashSet<String>()
        val than = traLoi.lines().mapNotNull { dong ->
            val moi = THE.replace(dong) { m -> m.groupValues[1].split(';').forEach { if (it.isNotBlank()) nguon.add(it.trim()) }; "" }
            // Dòng chỉ có mỗi thẻ nguồn thì bỏ luôn dòng.
            if (moi != dong && moi.none { it.isLetterOrDigit() }) null else moi
        }.joinToString("\n").trim()
        if (nguon.isEmpty()) return traLoi
        return than + "\n\n**Nguồn:**\n" + nguon.joinToString("\n") { "- [${tenHien(it)}]" }
    }
}
