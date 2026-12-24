package com.drtamphuc.aiteam.os.lesson

/**
 * Tóm tắt buổi học đủ ý theo 80/20: phần cốt lõi đứng đầu, phần đầy đủ theo trình tự bài nằm sau (khớp với máy chủ core/tom-tat-hoc.js).
 * Đủ ý nhờ cách ghép chứ không nhờ lời dặn: từng đoạn bài được rút ý riêng, soát lại với chính đoạn đó, rồi ghép nguyên vào bản cuối.
 */
object TomTatHoc {
    const val LUAT = """Quy tắc bắt buộc:
- Chỉ dùng dữ liệu được đưa. Không bịa, không suy diễn liều lượng, chỉ định, số liệu. Giữ nguyên con số, tên thuốc, tên huyệt, tên nghiệm pháp, phân độ, tiêu chuẩn.
- Lời chép do máy nghe nên có từ sai âm: sửa khi slide hoặc ngữ cảnh cho thấy rõ từ đúng; không chắc thì ghi "(nghe không rõ)".
- Không mô tả tài liệu (bìa, tác giả, trường), không lời khuyên chung, không mở đầu hay kết luận. Bỏ chuyện điểm danh, trò chuyện riêng, câu mời đăng ký kênh.
- Mỗi gạch đầu dòng một ý, ghi [mm:ss] hoặc (tr. N) khi biết."""
    private const val COT_LOI = """## Ý chính
(6–12 ý cốt lõi, xếp theo mức quan trọng, mỗi ý nói rõ vì sao then chốt nếu bài có nói)
## Định nghĩa
(- **thuật ngữ**: nghĩa ngắn)
## Giảng viên nhấn mạnh
(điều thầy cô nhắc nhiều, dặn kỹ, nói sẽ thi, và ý tại các mốc người học đánh dấu)
## Cần hỏi lại
(chỉ khi người học có ghi câu cần hỏi; trả lời nếu bài có nói)
## Câu hỏi ôn
(5–10 câu phủ đều các mục của bài, mỗi câu kèm đáp án ngắn)"""
    const val MUC_DAY_DU = "## Toàn bộ nội dung theo bài"
    /** Bản một lượt, dùng khi nhờ app AI khác. */
    const val QUY_TAC = LUAT + "\nMục nào không có dữ liệu thì bỏ hẳn. Chỉ trả về Markdown, đúng các mục và thứ tự:\n" + COT_LOI + "\n" + MUC_DAY_DU +
        "\n(mọi ý kiến thức của bài theo đúng trình tự, chia mục nhỏ bằng ###, không bỏ ý nào)"

    /** Cỡ một đoạn đưa cho AI trên mạng và cho AI trong máy. */
    const val DAI_MANG = 24_000
    const val DAI_MAY = 2_000

    data class KetQua(val md: String, val phan: Int, val hong: Int)

    private fun loiRut(ten: String, i: Int, n: Int, noi: String) = "Rút TOÀN BỘ kiến thức trong phần $i/$n của bài giảng \"$ten\", không chọn lọc, không bỏ ý nhỏ: định nghĩa, nguyên nhân, cơ chế, phân loại, triệu chứng, chẩn đoán, điều trị, con số, ví dụ ca bệnh, điều thầy cô dặn hoặc nói sẽ thi.\n" +
        LUAT + "\nTrình bày: \"### tên mục nhỏ\" theo đúng thứ tự bài, dưới là gạch đầu dòng, có thể lùi một cấp. Phần này không có kiến thức nào thì chỉ trả về: TRỐNG\n\n" + noi
    private fun loiSoat(noi: String, y: String) = "So bản rút ý với nội dung gốc. Liệt kê những ý kiến thức CÓ trong gốc mà bản rút CHƯA có, mỗi ý một gạch đầu dòng, kèm [mm:ss] hoặc (tr. N) khi biết. Không lặp ý đã có, không thêm điều gốc không nói. Không thiếu gì thì chỉ trả về: ĐỦ\n\n=== BẢN RÚT ===\n$y\n\n$noi"
    private fun loiCotLoi(ten: String, y: String, ghi: String) = "Từ các ý đã rút của bài giảng \"$ten\", viết phần cốt lõi theo nguyên tắc 80/20: khoảng 20% kiến thức mà nắm chắc thì hiểu và làm được 80% bài.\n" + LUAT +
        "\nMục nào không có dữ liệu thì bỏ hẳn. Chỉ trả về Markdown, đúng các mục và thứ tự:\n" + COT_LOI + "\n\n=== GHI CHÚ VÀ MỐC CỦA NGƯỜI HỌC ===\n" + ghi.ifBlank { "(không)" } + "\n\n=== CÁC Ý ĐÃ RÚT ===\n" + y

    /** Cắt theo đoạn, không mất chữ nào; đoạn quá dài thì cắt ở cuối câu. */
    internal fun chia(t: String, dai: Int): List<String> {
        val kq = mutableListOf<String>(); val gom = StringBuilder()
        fun xa() { if (gom.isNotBlank()) kq += gom.toString().trim(); gom.clear() }
        for (d in t.trim().split(Regex("\n(?=\\[(?:\\d+:)?\\d{1,3}:\\d{2}])|\n{2,}"))) {
            if (gom.isNotEmpty() && gom.length + d.length > dai) xa()
            var con = d
            while (con.length > dai) {
                val cat = Regex("[.!?…;\n] ?").findAll(con.take(dai)).lastOrNull()?.range?.last?.plus(1)?.takeIf { it > dai / 2 } ?: con.lastIndexOf(' ', dai).takeIf { it > dai / 2 } ?: dai
                kq += con.take(cat).trim(); con = con.drop(cat)
            }
            if (gom.isNotEmpty()) gom.append('\n'); gom.append(con)
        }
        xa(); return kq.filter { it.isNotBlank() }
    }

    internal fun nguon(loiChep: String?, slide: String?, dai: Int): List<String> =
        chia(loiChep.orEmpty(), dai).map { "=== LỜI GIẢNG ĐÃ CHÉP ===\n$it" } + chia(slide.orEmpty(), dai).map { "=== CHỮ TRÊN SLIDE/PDF ===\n$it" }

    private fun chiLa(t: String, tu: String) = Regex("^[\\s*_\"'.]*$tu[\\s*_\"'.]*$", RegexOption.IGNORE_CASE).matches(t)
    private fun sach(t: String) = t.trim().replace(Regex("^```(?:markdown)?\n?|\n?```$"), "").replace(Regex("(?m)^#{1,2} "), "### ").trim()

    /** [hoi] gọi AI một lượt. [soat] = false cho AI trong máy (đoạn đã ngắn, máy yếu). [toiDaCot] là cỡ tối đa của danh sách ý đưa vào bước viết phần cốt lõi. */
    suspend fun tomTatDu(ten: String, loiChep: String?, slide: String?, ghi: String, dai: Int = DAI_MANG, soat: Boolean = true, toiDaCot: Int = 200_000,
                         tienDo: (Int, Int) -> Unit = { _, _ -> }, hoi: suspend (String) -> String): KetQua {
        val ds = nguon(loiChep, slide, dai).ifEmpty { listOf(ghi).filter { it.isNotBlank() }.map { "=== GHI CHÚ CỦA NGƯỜI HỌC ===\n$it" } }
        val y = mutableListOf<String>(); var hong = 0; var chuaSoat = 0; var dau: Throwable? = null
        suspend fun haiLan(c: String): String = try { hoi(c) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { hoi(c) }
        ds.forEachIndexed { i, noi ->
            tienDo(i + 1, ds.size)
            try {
                var r = sach(haiLan(loiRut(ten, i + 1, ds.size, noi)))
                if (r.isNotBlank() && !chiLa(r, "TRỐNG")) {
                    if (soat) try {
                        val t = sach(haiLan(loiSoat(noi, r))).lines().filter { Regex("^\\s*[-*•]").containsMatchIn(it) }
                        if (t.isNotEmpty()) r += "\n### Bổ sung khi soát lại\n" + t.joinToString("\n")
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { chuaSoat++ } else chuaSoat++
                    y += r
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { hong++; if (dau == null) dau = e }
        }
        if (y.isEmpty()) { dau?.let { throw it }; return KetQua("", ds.size, hong) }
        val day = y.joinToString("\n")
        // Danh sách ý quá dài với AI trong máy: lấy đều ở mọi phần bài, không chỉ phần đầu.
        val cho = if (day.length <= toiDaCot) day else y.joinToString("\n") { it.take(toiDaCot / y.size) }
        val cot = runCatching { haiLan(loiCotLoi(ten, cho, ghi)).trim().replace(Regex("^```(?:markdown)?\n?|\n?```$"), "").let { t -> Regex("(?m)^## ").find(t)?.let { t.substring(it.range.first) } ?: t } }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault("")
        val luu = when {
            hong > 0 -> "\n\n> Chưa đủ: $hong/${ds.size} phần bài AI chưa đọc được. Bấm Phân tích lại để bổ sung."
            chuaSoat > 0 -> "\n\n> $chuaSoat/${ds.size} phần chưa được soát lại lần hai."
            else -> ""
        }
        return KetQua((if (cot.isBlank()) "" else "$cot\n\n") + MUC_DAY_DU + "\n" + day + luu, ds.size, hong)
    }

    /** Mốc, trang và ghi chú của người học, đưa kèm khi viết phần cốt lõi. */
    fun ghiCuaToi(m: LessonStore.Meta, ghiTrenPdf: String): String =
        listOf(m.ghi.sortedBy { it.s }.joinToString("\n") { with(LessonStore) { it.dong() } }, m.notes.trim(), ghiTrenPdf.trim()).filter { it.isNotBlank() }.joinToString("\n")

    /** Khoảng 5 giờ giảng; dài hơn thì nói rõ là chưa đủ chứ không cắt im lặng. */
    const val LOI_TOI_DA = 240_000

    /** Đủ dữ liệu để AI tóm tắt kiến thức không (không đủ thì không gọi AI). */
    fun duDuLieu(loiChep: String?, m: LessonStore.Meta, ghiTrenPdf: String, chuPdf: String? = null): Boolean {
        val ghi = m.ghi.sumOf { it.chu.length } + m.notes.length + ghiTrenPdf.length
        return (loiChep?.length ?: 0) >= 300 || ghi >= 150 || (chuPdf?.length ?: 0) >= 300
    }

    /** Lý do ngắn khi chưa đủ dữ liệu. */
    fun lyDoThieu(loiChep: String?): String =
        if (loiChep == null) "Cuộc họp này chưa đủ nội dung để AI tóm tắt: chưa có lời giảng (làm bước ① trước) và ghi chú còn quá ít."
        else "Cuộc họp này chưa đủ nội dung để AI tóm tắt: lời giảng quá ngắn và ghi chú còn quá ít."

    /** Bỏ các mục AI vẫn để trống hoặc ghi "không có…". */
    fun lamGon(md: String): String {
        fun rong(t: String) = t.trim().length <= 3 || Regex("^[-_*(\\s]*(không có|chưa có|không thấy)", RegexOption.IGNORE_CASE).containsMatchIn(t.trim())
        return md.trim().split(Regex("\n(?=## )")).mapNotNull { k ->
            val phan = k.split(Regex("\n(?=### )"))
            val giu = phan.drop(1).filterNot { rong(it.replace(Regex("^### .*\n?"), "")) }
            if (giu.isNotEmpty() || !rong(phan[0].replace(Regex("^#{2,3} .*\n?"), ""))) (listOf(phan[0]) + giu).joinToString("\n") { it.trim() } else null
        }.joinToString("\n\n").trim()
    }

    fun loi(m: LessonStore.Meta, loiChep: String?, ghiTrenPdf: String, chuPdf: String? = null): String = """Tóm tắt KIẾN THỨC CHUYÊN MÔN của cuộc họp "${m.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ")}" để người học y khoa ôn lại nhanh.
$QUY_TAC

=== MỐC VÀ GHI CHÚ CỦA NGƯỜI HỌC ===
${m.ghi.sortedBy { it.s }.joinToString("\n") { with(LessonStore) { it.dong() } }.ifBlank { "(không)" }}
${m.notes.ifBlank { "" }}
${ghiTrenPdf}

=== TRANG PDF THEO THỜI GIAN ===
${m.pages.joinToString("; ") { "${LessonStore.moc(it.first)} → tr.${it.second}" }.ifBlank { "(không)" }}

=== CHỮ TRONG SLIDE/PDF BÀI GIẢNG (máy đọc từ trang, có thể sai vài chữ) ===
${chuPdf?.take(LOI_TOI_DA) ?: "(không)"}

=== LỜI GIẢNG ĐÃ CHÉP ===
${loiChep?.let { if (it.length <= LOI_TOI_DA) it else it.take(LOI_TOI_DA) + "\n(Bài còn phần sau chưa đưa vào; ghi rõ ở cuối Ý chính là bản tóm tắt chưa gồm phần cuối.)" } ?: "(không)"}"""

    /** Văn bản đầy đủ để xuất Word. */
    fun banWord(m: LessonStore.Meta, tomTat: String, loiChep: String?): String = buildString {
        append("# ").append(m.title.removePrefix("Cuộc họp: ").removePrefix("Buổi học: ")).append("\n\n")
        val ngay = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US).format(java.util.Date(m.t0))
        append("*Ngày ").append(ngay)
        if (m.dur > 0) append(" · thời lượng ").append(LessonStore.moc(m.dur))
        val tr = m.pages.map { it.second }.distinct()
        if (tr.isNotEmpty()) append(" · trang PDF đã mở: ").append(tr.joinToString(", "))
        append("*\n\n")
        append(tomTat.replace(Regex("^## Ý chính buổi học \\(.*\\)\n"), "").trim()).append("\n\n")
        val ghi = m.ghiChuDayDu()
        if (ghi.isNotBlank()) append("## Ghi chú của tôi\n").append(ghi).append("\n\n")
        // Quy định của sếp: bản tóm tắt không kèm phụ lục chép lời giảng.
    }
}
