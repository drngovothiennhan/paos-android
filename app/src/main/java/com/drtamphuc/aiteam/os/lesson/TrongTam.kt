package com.drtamphuc.aiteam.os.lesson

import com.drtamphuc.aiteam.os.lesson.LessonStore.GhiNhanh
import org.json.JSONObject
import java.text.Normalizer

/**
 * Trọng tâm của một buổi, tìm sẵn không đợi người học đánh dấu: luật trên máy cho kết quả ngay (không cần mạng, không cần AI),
 * AI đọc cả bài rồi bổ sung (kèm lý do, thuật ngữ, câu ôn) và đè lên khi có.
 */
object TrongTam {
    enum class Loai(val nhan: String) { QUAN_TRONG("Trọng tâm"), THI("Sẽ thi"), THUAT_NGU("Thuật ngữ"), HOI("Hỏi lại") }
    /** [so] là vị trí đoạn trong danh sách của [TroGiang.chiaDoan]. */
    data class Diem(val so: Int, val loai: Loai, val ly: String)
    data class ThuatNgu(val tu: String, val nghia: String)
    data class CauHoi(val hoi: String, val dap: String)
    data class Ket(val diem: List<Diem>, val thuatNgu: List<ThuatNgu>, val cauHoi: List<CauHoi>, val tuAi: Boolean)

    const val KHOA_AI = "TU_PHAN_TICH"

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()

    private val CUE_THI = listOf("se thi", "ra thi", "thi cuoi", "de thi", "co trong de", "se hoi")
    private val CUE_QUAN_TRONG = listOf("quan trong", "chu y", "luu y", "can nho", "ghi nho", "nho ky", "trong tam", "dac biet", "nhan manh", "dung quen", "bat buoc", "diem mau chot")
    private val CUE_THUAT_NGU = listOf("goi la", "nghia la", "dinh nghia", "khai niem")
    private val DANG_THUAT_NGU = Regex("^[-*•]?\\s*\\*\\*[^*]{2,40}\\*\\*\\s*[:—–-]")

    private fun tenLoai(l: String) = when (l) { "thi" -> Loai.THI; "quan-trong" -> Loai.QUAN_TRONG; "dinh-nghia" -> Loai.THUAT_NGU; "cau-hoi" -> Loai.HOI; else -> null }

    /** Luật trên máy: từ khoá giảng viên hay dùng, kiểu trình bày của thuật ngữ, và các mốc người học đã bấm trong buổi. */
    fun theoLuat(doan: List<TroGiang.Doan>, ghi: List<GhiNhanh>): Ket {
        val kq = linkedMapOf<Int, Diem>()
        doan.forEachIndexed { i, d ->
            if (d.tieuDe) return@forEachIndexed
            val f = fold(d.md)
            val cu = CUE_THI.firstOrNull { it in f }?.let { Diem(i, Loai.THI, "Có \"" + tuGoc(d.md, it) + "\"") }
                ?: CUE_QUAN_TRONG.firstOrNull { it in f }?.let { Diem(i, Loai.QUAN_TRONG, "Có \"" + tuGoc(d.md, it) + "\"") }
                ?: (if (DANG_THUAT_NGU.containsMatchIn(d.md)) Diem(i, Loai.THUAT_NGU, "Thuật ngữ in đậm") else null)
                ?: CUE_THUAT_NGU.firstOrNull { it in f }?.let { Diem(i, Loai.THUAT_NGU, "Có định nghĩa") }
            if (cu != null) kq[i] = cu
        }
        // Mốc người học bấm: gán cho đoạn có giờ gần nhất (trong vòng 60 giây).
        ghi.forEach { g ->
            val loai = tenLoai(g.loai) ?: return@forEach
            val gan = doan.withIndex().filter { !it.value.tieuDe && it.value.giay != null }
                .minByOrNull { kotlin.math.abs(it.value.giay!! - g.s) }?.takeIf { kotlin.math.abs(it.value.giay!! - g.s) <= 60 } ?: return@forEach
            kq[gan.index] = Diem(gan.index, loai, "Bạn đã đánh dấu lúc ${LessonStore.moc(g.s)}")
        }
        return Ket(kq.values.sortedBy { it.so }, emptyList(), emptyList(), false)
    }

    /** Lấy đúng cụm từ khoá như người nói viết (có dấu) để làm lý do. */
    private fun tuGoc(md: String, cueKhongDau: String): String {
        val f = fold(md)
        val i = f.indexOf(cueKhongDau)
        return if (i >= 0 && f.length == md.length) md.substring(i, i + cueKhongDau.length) else cueKhongDau
    }

    /** Lời nhờ AI: đọc cả bài, trả JSON có số đoạn. Đề mục không được đánh số. */
    fun loiNhoAi(bai: String, doan: List<TroGiang.Doan>): String = buildString {
        appendLine("Bạn là trợ giảng của người học y khoa. Đọc bài \"$bai\" dưới đây, các đoạn được đánh số [n].")
        appendLine("Chọn tối đa 8 đoạn người học cần tập trung nhất, 8 thuật ngữ cần học, 5 câu hỏi ôn kèm đáp án ngắn. Chỉ dựa vào nội dung bài, không bịa liều lượng hay số liệu.")
        appendLine("Trả về DUY NHẤT một đối tượng JSON, không thêm chữ nào khác, dạng:")
        appendLine("""{"trong_tam":[{"so":3,"loai":"quan_trong|thi|thuat_ngu|hoi","ly":"lý do dưới 12 chữ"}],"thuat_ngu":[{"tu":"...","nghia":"..."}],"cau_hoi":[{"hoi":"...","dap":"..."}]}""")
        appendLine()
        appendLine("=== NỘI DUNG ===")
        doan.forEachIndexed { i, d -> if (!d.tieuDe) appendLine("[$i] ${d.md.take(900)}") }
    }

    private fun loaiTuAi(s: String) = when (s.lowercase().replace('-', '_')) {
        "thi" -> Loai.THI; "thuat_ngu" -> Loai.THUAT_NGU; "hoi" -> Loai.HOI; else -> Loai.QUAN_TRONG
    }

    /** Đọc câu trả lời của AI; chịu được chữ thừa, khung ```json, lời ký tên cuối. Hỏng hoặc rỗng thì null. */
    fun doc(tho: String, soDoan: Int): Ket? {
        val a = tho.indexOf('{'); val b = tho.lastIndexOf('}')
        if (a < 0 || b <= a) return null
        val j = runCatching { JSONObject(tho.substring(a, b + 1)) }.getOrNull() ?: return null
        val diem = j.optJSONArray("trong_tam")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.mapNotNull { o ->
                val so = o.optInt("so", -1)
                if (so !in 0 until soDoan) null else Diem(so, loaiTuAi(o.optString("loai")), o.optString("ly").trim().take(80))
            }.distinctBy { it.so }.sortedBy { it.so }
        }.orEmpty()
        val tn = j.optJSONArray("thuat_ngu")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .map { ThuatNgu(it.optString("tu").trim(), it.optString("nghia").trim()) }.filter { it.tu.isNotBlank() } }.orEmpty()
        val ch = j.optJSONArray("cau_hoi")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .map { CauHoi(it.optString("hoi").trim(), it.optString("dap").trim()) }.filter { it.hoi.isNotBlank() } }.orEmpty()
        if (diem.isEmpty() && tn.isEmpty() && ch.isEmpty()) return null
        return Ket(diem, tn, ch, true)
    }

    /** AI đè lên luật ở đoạn cả hai cùng thấy; đoạn chỉ luật thấy vẫn giữ (luật là điều người nói nói ra rõ ràng). */
    fun gop(luat: Ket, ai: Ket?): Ket {
        if (ai == null) return luat
        val theoSo = linkedMapOf<Int, Diem>()
        luat.diem.forEach { theoSo[it.so] = it }
        ai.diem.forEach { theoSo[it.so] = it }
        return Ket(theoSo.values.sortedBy { it.so }, ai.thuatNgu, ai.cauHoi, true)
    }

    /** Kết quả AI đã lưu trong buổi (khoá bắt đầu bằng [KHOA_AI]); null nếu chưa có. */
    fun daLuu(giang: Map<String, String>, soDoan: Int): Ket? =
        giang.entries.filter { it.key.startsWith("$KHOA_AI:") }.lastOrNull()?.let { doc(it.value, soDoan) }
}
