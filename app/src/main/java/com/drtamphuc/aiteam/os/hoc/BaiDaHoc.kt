package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import com.drtamphuc.aiteam.os.brain.CachLam
import com.drtamphuc.aiteam.os.lesson.LessonStore

/** Hỏi ôn một môn thì AI dựa vào chính bài người học đã ghi, không ôn chung chung theo giáo trình. */
object BaiDaHoc {
    private val ON = Regex("""\b(on|tom tat|y chinh|do toi|trac nghiem|cau hoi|the ghi nho|ke hoach|hoc lai|bai hom truoc|buoi truoc)\b""")
    private val BO = setOf("on", "nhanh", "tap", "thi", "truoc", "gio", "hoc", "y", "chinh", "cho", "toi", "em", "mon", "bai", "buoi", "tom", "tat", "tao", "cau", "hoi", "trac", "nghiem", "ve", "co", "dap", "an", "do", "ke", "hoach", "ngay", "lap", "the", "ghi", "nho", "cua", "va", "lam", "giup", "hop", "cuoc", "so")
    internal fun tu(s: String) = CachLam.khongDau(s).replace(Regex("""\biii\b"""), "3").replace(Regex("""\bii\b"""), "2").replace(Regex("""\bi\b"""), "1").split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }

    /** Các buổi khớp môn trong câu hỏi, mới nhất trước. "Nội cơ sở II" và "noi co so 2" là một. */
    fun khop(hoi: String, ds: List<LessonStore.Meta>): List<LessonStore.Meta> {
        val h = tu(hoi)
        if (!ON.containsMatchIn(h.joinToString(" "))) return emptyList()
        return ds.filter { m ->
            if (m.tomTat.isNullOrBlank()) return@filter false
            val t = tu(LichTruong.tach(m.title.substringAfter(": ", m.title)).mon)
            val chinh = t.filter { it !in BO && it.any(Char::isLetter) }
            val so = h.filter { it.length == 1 && it[0].isDigit() }
            chinh.isNotEmpty() && chinh.first() in h && chinh.count { it in h } * 2 >= chinh.size && (t.none { it.length == 1 && it[0].isDigit() } || so.isEmpty() || t.any { it in so })
        }.sortedByDescending { it.t0 }.take(2)
    }

    fun nguCanh(c: Context, hoi: String): String = runCatching {
        khop(hoi, LessonStore.all(c)).joinToString("\n\n") { "Bài người học đã ghi, \"${it.title}\":\n" + it.tomTat!!.take(2500) }
    }.getOrDefault("")
}
