package com.drtamphuc.aiteam.os.ai

import android.content.Context
import com.drtamphuc.aiteam.os.brain.CachLam
import com.drtamphuc.aiteam.os.util.Docx
import com.drtamphuc.aiteam.os.util.Pptx
import com.drtamphuc.aiteam.os.util.Xlsx
import java.io.File

/**
 * Bản phổ thông tự làm ra tệp Word, Excel, PowerPoint ngay trên máy: AI của người dùng viết nội dung, máy đóng thành tệp thật.
 * Không cần máy chủ. Tệp nằm trong thư mục tài liệu của PAOS nên mở, sửa, chia sẻ được liền.
 */
object TaoTep {
    enum class Loai(val duoi: String, val ten: String) { WORD("docx", "Word"), EXCEL("xlsx", "Excel"), CHIEU("pptx", "PowerPoint") }

    /** Tiền tố đường dẫn của tệp nằm sẵn trên máy, để thẻ tệp không đi tìm ở máy chủ. */
    const val TREN_MAY = "tren-may/"

    private val HOI = Regex("\\b(cach|la gi|the nao|lam sao|tai sao|vi sao|co nen|bao nhieu|o dau|huong dan)\\b")
    private val LAM = Regex("\\b(tao|soan|viet|lam|lap|xuat|chuyen|dua|ghi|thiet ke|gom|thong ke)\\b")
    private val EXCEL = Regex("\\b(excel|xlsx|bang tinh)\\b")
    private val CHIEU = Regex("\\b(powerpoint|power point|pptx|slide|slides|trinh chieu|thuyet trinh)\\b")
    private val WORD = Regex("\\b(word|docx)\\b")
    // Những thứ làm ra là để in, nộp, gửi: người dùng cần tệp chứ không cần một đoạn chữ trong khung chat.
    private val GIAY_TO = Regex("\\b(?:soan|viet|lam|lap|tao)\\b(?: \\w+){0,4} (?:don xin|cong van|bao cao|to trinh|ke hoach|bien ban|giay moi|giay de nghi|hop dong|giao an|de cuong|de thi|de kiem tra|quyet dinh|thong bao)\\b")

    /** Câu này có cần ra tệp không, và là loại nào. Câu hỏi "cách làm…" thì trả lời bằng chữ. */
    fun loai(cau: String): Loai? {
        val t = " " + CachLam.khongDau(cau.lowercase()).replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        if (HOI.containsMatchIn(t)) return null
        if (LAM.containsMatchIn(t)) {
            if (EXCEL.containsMatchIn(t)) return Loai.EXCEL
            if (CHIEU.containsMatchIn(t)) return Loai.CHIEU
            if (WORD.containsMatchIn(t)) return Loai.WORD
        }
        return if (GIAY_TO.containsMatchIn(t)) Loai.WORD else null
    }

    /** Việc làm tệp: loại, và có phải sửa tệp vừa làm hoặc tệp người dùng gửi kèm không. */
    class YeuCau(val loai: Loai, val suaTepTruoc: Boolean = false, val suaTepGui: Boolean = false)

    private val SUA = Regex("^ (hay |em |giup |nho |cho |minh |toi |anh |chi )*(sua|them|bo|xoa|doi|viet lai|rut gon|dich|chen|cap nhat|dien|chinh|sap xep) ")
    // "Thêm việc…", "đổi màu nền", "xoá nhắc" là lệnh cho PAOS, không phải sửa tệp vừa làm.
    private val KHONG_PHAI_TEP = Regex(" (viec|nhac|lich|bao thuc|ghi chu|giao dien|che do|hinh nen|anh nay|cuoc hen) ")

    fun yeuCau(cau: String, tepGui: List<String>, tepTruoc: String?): YeuCau? {
        fun theoDuoi(ten: String) = Loai.entries.firstOrNull { ten.endsWith("." + it.duoi, true) }
        val t = " " + CachLam.khongDau(cau.lowercase()).replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        val sua = SUA.containsMatchIn(t) && !HOI.containsMatchIn(t)
        tepGui.firstNotNullOfOrNull(::theoDuoi)?.let { goc -> if (sua) return YeuCau(loai(cau) ?: goc, suaTepGui = true) }
        if (tepGui.isEmpty() && sua && tepTruoc != null && !KHONG_PHAI_TEP.containsMatchIn(t)) theoDuoi(tepTruoc)?.let { return YeuCau(it, suaTepTruoc = true) }
        return loai(cau)?.let { YeuCau(it) }
    }

    fun cauHoi(cau: String, nguon: String, sua: Boolean): String = when {
        nguon.isBlank() -> cau
        sua -> "Nội dung tệp hiện có:\n$nguon\n\nYêu cầu sửa: $cau\nTrả lại TOÀN BỘ nội dung sau khi sửa, phần không được nhắc tới thì giữ nguyên."
        else -> "$nguon\n\n$cau"
    }

    private fun banGoc(goc: File, ten: String) = File(File(goc, "tao-tep"), "$ten.md")
    /** Nội dung chữ của tệp PAOS vừa làm, để sửa tiếp bằng lời. */
    fun nguon(goc: File, duong: String): String = banGoc(goc, duong.removePrefix(TREN_MAY)).takeIf { it.isFile }?.readText() ?: error("Không còn bản nội dung của tệp này. Bạn đính kèm tệp rồi nhờ sửa nhé.")

    private const val CHUNG = "Dòng đầu tiên ghi đúng dạng \"TÊN: <tên tệp ngắn, có dấu, không đuôi>\". Từ dòng thứ hai là nội dung hoàn chỉnh bằng Markdown, dùng được ngay. " +
        "Không chào hỏi, không giải thích, không nhắc tới Markdown. Chỗ thiếu thông tin thì để \"……\" cho người dùng điền, không bịa tên, số liệu, ngày tháng hay nguồn. Không lặp lại nhãn (viết \"Lý do: …\" chỉ một lần)."

    fun lenh(l: Loai): String = when (l) {
        Loai.WORD -> "Bạn soạn văn bản tiếng Việt để in và nộp. $CHUNG Dùng # cho tên văn bản, ## và ### cho mục, bảng khi có số liệu. Đơn từ và văn bản hành chính có quốc hiệu, nơi nhận, chỗ ký theo thông lệ Việt Nam."
        Loai.EXCEL -> "Bạn lập bảng tính. $CHUNG Nội dung chỉ gồm bảng Markdown (dòng đầu là tên cột, có dòng |---|); nhiều bảng thì mỗi bảng đứng sau một dòng ## tên bảng. Ô số chỉ ghi số, không kèm chữ; đơn vị để ở tên cột."
        Loai.CHIEU -> "Bạn soạn bài trình chiếu. $CHUNG Trang bìa là một dòng # tên bài và một dòng phụ đề. Mỗi trang sau là một dòng ## tiêu đề nói rõ ý chính, dưới là 3 đến 6 gạch đầu dòng ngắn, mỗi ý dưới 120 ký tự. Người dùng không nói số trang thì làm 8 đến 12 trang, trang cuối là tóm lại."
    }

    /** Tách "TÊN: …" và nội dung. AI quên dòng tên thì lấy tiêu đề đầu tiên. */
    fun tach(tra: String): Pair<String, String> {
        var s = tra.trim().removePrefix("\uFEFF")
        Regex("^```[a-z]*\\s*\\n([\\s\\S]*?)\\n```\\s*$").find(s)?.let { s = it.groupValues[1].trim() }
        val dau = s.lineSequence().firstOrNull().orEmpty().trim()
        val m = Regex("^[*_]*T[ÊE]N[*_]*\\s*:[*_\\s]*(.+?)[*_]*$", RegexOption.IGNORE_CASE).find(dau)
        val than = if (m != null) s.substringAfter('\n', "").trim() else s
        val ten = m?.groupValues?.get(1) ?: than.lineSequence().firstOrNull { it.startsWith("#") }?.trimStart('#', ' ').orEmpty()
        return ten.replace(Regex("\\.(docx|xlsx|pptx)$", RegexOption.IGNORE_CASE), "").replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().take(60).ifBlank { "Tài liệu PAOS" } to than
    }

    /** Ghi thành tệp, không đè tệp cũ trùng tên. */
    fun ghi(thu: File, goc: File, l: Loai, tra: String): File {
        val (ten, md) = tach(tra)
        require(md.isNotBlank()) { "AI chưa viết được nội dung. Bạn nói rõ hơn cần tệp gì nhé." }
        if (l == Loai.EXCEL) require(Xlsx.bang(md).any { b -> b.size > 1 && b.maxOf { it.size } > 1 }) { "AI chưa lập được bảng. Bạn nói rõ cần những cột nào nhé." }
        thu.mkdirs()
        val f = generateSequence(1) { it + 1 }.map { File(thu, ten + (if (it == 1) "" else " ($it)") + "." + l.duoi) }.first { !it.exists() }
        banGoc(goc, f.name).apply { parentFile?.mkdirs() }.writeText(md)
        return when (l) { Loai.WORD -> Docx.ghi(md, f); Loai.EXCEL -> Xlsx.ghi(md, f); Loai.CHIEU -> Pptx.ghi(md, f) }
    }

    /** Đường dẫn cho thẻ tệp → tệp thật; chỉ nhận tệp trong đúng thư mục tài liệu của PAOS. */
    fun tep(thu: File, duong: String): File? {
        if (!duong.startsWith(TREN_MAY)) return null
        val f = File(thu, duong.removePrefix(TREN_MAY))
        return f.takeIf { it.canonicalFile.parentFile == thu.canonicalFile && it.isFile }
    }

    fun loiXong(l: Loai, f: File, sua: Boolean = false): String = (if (sua) "Em đã sửa thành bản mới, bản cũ vẫn còn. Tệp" else "Xong rồi, tệp") + " ${l.ten} \"${f.nameWithoutExtension}\" ở ngay dưới. Chạm để xem, sửa hoặc gửi đi." +
        (if (l == Loai.WORD) " Chỗ có dấu …… là phần cần điền thêm." else "")
}
