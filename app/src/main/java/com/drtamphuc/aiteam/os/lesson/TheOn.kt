package com.drtamphuc.aiteam.os.lesson

import android.content.Context
import java.time.LocalDate

/** Thẻ ôn lấy từ mục "Định nghĩa" và "Câu hỏi ôn" của bản tóm tắt, ôn giãn dần: nhớ thì lâu hơn mới hỏi lại. */
object TheOn {
    data class The(val truoc: String, val sau: String)

    private val CACH = listOf(1L, 3L, 7L, 14L, 30L)
    private val GACH = Regex("^\\s*(?:[-*+]|\\d+[.)])\\s+")

    /** Các mục gạch đầu dòng của phần [ten]; dòng thụt vào được nối vào mục trước. */
    private fun muc(md: String, ten: String): List<String> {
        val than = md.split(Regex("\n(?=## )")).firstOrNull { it.trimStart().startsWith("## $ten") } ?: return emptyList()
        val ra = mutableListOf<String>()
        than.lines().drop(1).filter { it.isNotBlank() }.forEach { d ->
            if (GACH.containsMatchIn(d) && !d.startsWith("  ")) ra += d.replace(GACH, "")
            else if (ra.isNotEmpty()) ra[ra.lastIndex] = ra.last() + "\n" + d.trim().replace(GACH, "")
        }
        return ra
    }

    private val DINH = Regex("""(?:[#*\s]*Câu hỏi ôn(?: tập)?[:\s]*)?(?<!\d)(\d{1,2})[.)]\s+(?=\p{Lu})""")
    /** AI có lúc viết liền nhiều câu trên một dòng ("…mô kẽ) Câu hỏi ôn2. Sinh lý bệnh…?"): mỗi câu hỏi phải là một thẻ. */
    internal fun tachDinh(d: String): List<String> {
        if (d.indexOf('?').let { it < 0 || d.indexOf('?', it + 1) < 0 }) return listOf(d)
        val ra = mutableListOf<String>(); var dau = 0; var so = -1
        // Chỉ cắt ở số thứ tự tăng dần, đứng sau một câu hỏi và trước một câu hỏi khác, để không cắt nhầm số trong đáp án.
        DINH.findAll(d).forEach { m ->
            val n = m.groupValues[1].toInt()
            if ((so < 0 || n == so + 1) && d.substring(dau, m.range.first).contains('?') && d.indexOf('?', m.range.last) > 0) {
                ra += d.substring(dau, m.range.first); dau = m.range.last + 1; so = n
            }
        }
        return ra + d.substring(dau)
    }

    private fun gon(s: String) = s.replace("**", "").replace("__", "").trim().trim('*', '_', ' ', ':', '–', '—', '-', '→', '\n').trim()

    fun tach(md: String): List<The> {
        val dinhNghia = muc(md, "Định nghĩa").mapNotNull { d ->
            val m = Regex("^\\s*(\\*\\*.+?\\*\\*|[^:–—]{2,80}?)\\s*[:–—]\\s*(.+)$", RegexOption.DOT_MATCHES_ALL).find(d) ?: return@mapNotNull null
            The(gon(m.groupValues[1]), gon(m.groupValues[2]))
        }
        val cauHoi = muc(md, "Câu hỏi ôn").flatMap(::tachDinh).mapNotNull { d ->
            val i = d.indexOf('?')
            if (i < 0) return@mapNotNull null
            val sau = gon(d.substring(i + 1)).replace(Regex("^\\(?\\s*(đáp án|đáp|trả lời)\\s*[:.]?\\s*", RegexOption.IGNORE_CASE), "").let { if (it.endsWith(')') && it.count { c -> c == ')' } > it.count { c -> c == '(' }) it.dropLast(1) else it }
            The(gon(d.substring(0, i)) + "?", gon(sau))
        }
        return (dinhNghia + cauHoi).filter { it.truoc.length > 1 && it.sau.isNotBlank() }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("paos_the_on", Context.MODE_PRIVATE)
    private fun khoa(token: String, t: The) = "$token|${t.truoc}"

    fun denHan(c: Context, token: String, t: The, nay: LocalDate): Boolean {
        val v = prefs(c).getString(khoa(token, t), null) ?: return true
        return runCatching { !LocalDate.parse(v.substringAfter(';')).isAfter(nay) }.getOrDefault(true)
    }

    fun cham(c: Context, token: String, t: The, nho: Boolean, nay: LocalDate) {
        val hop = prefs(c).getString(khoa(token, t), null)?.substringBefore(';')?.toIntOrNull() ?: 0
        val ghi = if (nho) "${minOf(hop + 1, CACH.size)};${nay.plusDays(CACH[minOf(hop, CACH.size - 1)])}" else "0;$nay"
        prefs(c).edit().putString(khoa(token, t), ghi).apply()
    }
}
