package com.drtamphuc.aiteam.os.lesson

import java.util.regex.Pattern

/**
 * Bộ chép lời học từ video trên mạng nên gặp tiếng nhỏ hoặc im lặng hay "nghe" ra câu mời đăng ký kênh.
 * Bỏ các câu đó khỏi lời chép, giữ nguyên lời giảng quanh nó. Khớp với máy chủ core/loc-ao-giac.js.
 */
object LocAoGiac {
    private const val KENH = """(?:kênh|channel)(?:\s+(?:youtube|ghiền mì gõ|la\s?la\s?school|của (?:chúng )?(?:mình|tôi|em)))*"""
    private const val DE = """(?:\s*,?\s*(?:để|và)\s+(?:không bỏ lỡ|ủng hộ|nhận|xem|theo dõi|đón xem)[^.!?\n\[]{0,70}?(?:hấp dẫn|mới nhất|mới|tiếp theo|kênh của (?:chúng )?mình|mình|em|tôi))?"""
    private const val DUOI = """(?:\s+(?:nhé|nha|nhá|ạ))?[.!…]*"""
    private val CAU = Pattern.compile(listOf(
        """(?:(?:các bạn|mọi người)\s+)?(?:(?:hãy|nhớ|có thể|đừng quên|nhấn|bấm|like|share|và)[\s,]+)*(?:đăng k[ýí]|subscribe)\s+(?:cho\s+|vào\s+|theo dõi\s+)?$KENH$DE$DUOI""",
        """(?:cảm ơn|cám ơn|đảm ơn) (?:các bạn|mọi người|quý vị)(?: rất nhiều)? đã (?:theo dõi|xem|đón xem)(?: video| kênh)?(?:\s*(?:,|và|\.)?\s*hẹn gặp lại(?: các bạn)?(?: trong (?:những |các )?video (?:tiếp theo|sau|lần sau))?)?$DUOI""",
        """hẹn gặp lại(?: các bạn)? trong (?:những |các )?video (?:tiếp theo|sau|lần sau)$DUOI""",
        """(?:để )?không bỏ lỡ những video hấp dẫn$DUOI""", "ghiền mì gõ", """la\s?la\s?school""",
        """thanks for watching[.!]*""", """phụ đề (?:được )?(?:thực hiện|làm) bởi[^.\n]{0,40}""",
    ).joinToString("|"), Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE).toRegex()
    private val CHI_MOC = Regex("""^\[[\d:]+]$""")

    fun loc(t: String): String {
        val r = CAU.replace(t, " ")
        if (r == t) return t
        return r.replace(Regex("[ \t]{2,}"), " ").replace(Regex(" +([,.!?])"), "$1").lines().map { it.trim() }.filterNot { CHI_MOC.matches(it) }.joinToString("\n").trim()
    }
}
