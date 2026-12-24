package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import com.drtamphuc.aiteam.os.data.Note
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TheOn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Mạch học trong ngày: buổi đã học (bài tự ghi và biên bản PAOS ghi hộ) → thẻ ôn, việc được giao, bài trước của cùng môn.
 * Mọi màn (Trang chủ, Sáng nay, Khép ngày) hỏi chung chỗ này.
 */
object MachHoc {
    /** [noteId] khác null: nội dung nằm trong Ghi chú. */
    data class BuoiDaHoc(val token: String, val ten: String, val ngay: LocalDate, val md: String, val noteId: String? = null)

    private const val DAU = "# Biên bản họp online:"
    private val NGAY = Regex("""\*\*Thời gian:\*\*\s*(\d{4}-\d{2}-\d{2})""")

    fun tuGhiChu(n: Note, z: ZoneId = ZoneId.systemDefault()): BuoiDaHoc? {
        if (n.deleted || !n.text.startsWith(DAU)) return null
        val ngay = NGAY.find(n.text)?.let { runCatching { LocalDate.parse(it.groupValues[1]) }.getOrNull() }
            ?: Instant.ofEpochMilli(n.updatedAt).atZone(z).toLocalDate()
        return BuoiDaHoc(n.id, n.text.lineSequence().first().removePrefix(DAU).trim(), ngay, n.text, n.id)
    }

    /** Mới nhất trước. Gọi ở luồng nền. */
    suspend fun tai(c: Context): List<BuoiDaHoc> = runCatching {
        val z = ZoneId.systemDefault()
        val bai = LessonStore.all(c).filter { it.ketThuc }.mapNotNull { m -> m.tomTat?.let { BuoiDaHoc(m.token, m.title, Instant.ofEpochMilli(m.t0).atZone(z).toLocalDate(), it) } }
        (bai + OsDb.get(c).dao().allNotes().mapNotNull { tuGhiChu(it, z) }).sortedByDescending { it.ngay }
    }.getOrDefault(emptyList())

    fun the(ds: List<BuoiDaHoc>): List<Pair<String, TheOn.The>> = ds.flatMap { b -> TheOn.tach(b.md).map { b.token to it } }

    /** "Nội cơ sở II 22/12" cùng môn với "Nội cơ sở II"; "Ngoại cơ sở II" thì không. */
    fun cungMon(ten: String, mon: String): Boolean {
        val m = BaiDaHoc.tu(mon); val t = BaiDaHoc.tu(ten)
        return m.isNotEmpty() && t.windowed(m.size).any { it == m }
    }

    fun baiTruoc(mon: String, ds: List<BuoiDaHoc>): BuoiDaHoc? = ds.firstOrNull { cungMon(it.ten, mon) }

    /** Việc giao cho người học trong biên bản; phần của giảng viên thì bỏ. */
    fun viecGiao(md: String): List<String> {
        val than = md.split(Regex("\n(?=## )")).firstOrNull { it.trimStart().startsWith("## Việc cần làm") } ?: return emptyList()
        return than.lines().drop(1).mapNotNull { d ->
            val s = d.trim().takeIf { it.startsWith("- ") || it.startsWith("* ") }?.drop(2)?.trim() ?: return@mapNotNull null
            val ai = Regex("""^\*\*\[?([^*\]]{1,60})]?\*\*\s*:?\s*""").find(s)
            if (ai != null && Regex("giảng viên|thầy|cô ", RegexOption.IGNORE_CASE).containsMatchIn(ai.groupValues[1] + " ")) return@mapNotNull null
            (if (ai != null) s.substring(ai.range.last + 1) else s).replace("**", "").replace("_", "").trim().trimEnd('.').takeIf { it.length in 4..200 }?.replaceFirstChar { it.uppercase() }
        }.take(6)
    }
}
