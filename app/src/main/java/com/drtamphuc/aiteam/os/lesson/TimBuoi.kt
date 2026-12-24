package com.drtamphuc.aiteam.os.lesson

import java.text.Normalizer

/** Tìm từ khóa trong mọi cuộc họp (tên, tóm tắt, lời giảng, ghi chú, chữ trong PDF); gõ không dấu vẫn ra. */
object TimBuoi {
    data class Ket(val buoi: LessonStore.Meta, val trich: String)

    /** Bỏ dấu, chữ thường, giữ nguyên độ dài để cắt đúng đoạn trong bản gốc. */
    private fun khongDau(s: String): String = String(CharArray(s.length) { i ->
        when (val c = s[i].lowercaseChar()) {
            'đ' -> 'd'
            else -> Normalizer.normalize(c.toString(), Normalizer.Form.NFD)[0]
        }
    })

    fun tim(ds: List<LessonStore.Meta>, hoi: String, chuPdf: (LessonStore.Meta) -> String?): List<Ket> {
        val q = khongDau(Normalizer.normalize(hoi.trim(), Normalizer.Form.NFC))
        if (q.length < 2) return emptyList()
        return ds.mapNotNull { m ->
            val nguon = sequence {
                yield(m.title); m.tomTat?.let { yield(it) }; yield(m.ghiChuDayDu()); m.loiChep?.let { yield(it) }; chuPdf(m)?.let { yield(it) }
            }
            nguon.firstNotNullOfOrNull { goc ->
                val chu = Normalizer.normalize(goc, Normalizer.Form.NFC)
                val i = khongDau(chu).indexOf(q)
                if (i < 0) null else Ket(m, chu.substring((i - 40).coerceAtLeast(0), (i + q.length + 80).coerceAtMost(chu.length)).replace('\n', ' ').trim())
            }
        }
    }
}
