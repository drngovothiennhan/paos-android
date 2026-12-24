package com.drtamphuc.aiteam.os.lesson

import android.content.Context
import com.drtamphuc.aiteam.os.ai.LocalAi
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.ai.Prompt
import com.drtamphuc.aiteam.os.ai.SystemAi
import kotlinx.coroutines.flow.lastOrNull
import java.time.LocalDate

/** Trợ giảng: chia bài thành đoạn để chạm vào, soạn lời nhờ AI, lịch nhắc ôn và gọi AI ngay trong máy. */
object TroGiang {
    data class Doan(val md: String, val giay: Int?, val tieuDe: Boolean)

    enum class Viec(val nhan: String, val lenh: String) {
        GIANG_LAI("Giảng lại", "Giảng lại phần dưới đây cho người học y: lời dễ hiểu, đi từ ý lớn đến ý nhỏ, có một ví dụ lâm sàng nếu dữ liệu cho phép."),
        DINH_NGHIA("Định nghĩa", "Liệt kê các thuật ngữ trong phần dưới đây, mỗi dòng dạng **thuật ngữ**: nghĩa ngắn (kèm Hán Việt hoặc tiếng Anh nếu biết)."),
        TAP_TRUNG("Cần tập trung", "Chỉ ra tối đa 7 nội dung người học cần tập trung nhất trong phần dưới đây, xếp theo mức quan trọng, mỗi ý kèm lý do rất ngắn."),
        ON_TAP("Câu hỏi ôn", "Đặt 5 câu hỏi ôn từ phần dưới đây, mỗi câu kèm đáp án ngắn."),
        HOI("Hỏi bài", "Trả lời câu hỏi của người học dựa trên phần bài dưới đây."),
    }

    const val HE_THONG = "Bạn là trợ giảng của một người học y khoa. Trả lời tiếng Việt, Markdown gọn. " +
        "Chỉ dựa vào nội dung bài được đưa; không bịa liều lượng, chỉ định, số liệu. Điều bài không nói thì nói rõ là bài chưa đề cập."

    private val MOC = Regex("\\[(?:(\\d{1,2}):)?(\\d{1,3}):(\\d{2})")

    fun giayTrong(s: String): Int? = MOC.find(s)?.destructured?.let { (h, m, g) -> (h.toIntOrNull() ?: 0) * 3600 + m.toInt() * 60 + g.toInt() }

    /** Mỗi đề mục, gạch đầu dòng hoặc đoạn văn là một khối chạm được; đoạn chép lời quá dài cắt theo câu. */
    fun chiaDoan(md: String, dai: Int = 600): List<Doan> {
        val kq = mutableListOf<Doan>()
        val gom = StringBuilder()
        var giayChung: Int? = null
        fun xa() {
            val t = gom.toString().trim(); gom.clear()
            if (t.isEmpty()) return
            val g = giayTrong(t) ?: giayChung
            giayChung = g
            var phan = StringBuilder()
            t.split(Regex("(?<=[.!?…])\\s+")).forEach { cau ->
                if (phan.isNotEmpty() && phan.length + cau.length > dai) { kq += Doan(phan.toString(), g, false); phan = StringBuilder() }
                if (phan.isNotEmpty()) phan.append(' ')
                phan.append(cau)
            }
            if (phan.isNotEmpty()) kq += Doan(phan.toString(), g, false)
        }
        md.lineSequence().forEach { dong ->
            val t = dong.trim()
            when {
                t.isEmpty() -> xa()
                t.startsWith("#") -> { xa(); giayChung = null; kq += Doan(t, null, true) }
                t.startsWith("- ") || t.startsWith("* ") || Regex("^\\d+[.)] ").containsMatchIn(t) || t.startsWith("|") -> {
                    xa(); kq += Doan(t, giayTrong(t), false)
                }
                else -> { if (gom.isNotEmpty()) gom.append(' '); gom.append(t) }
            }
        }
        xa()
        return kq
    }

    fun loi(v: Viec, noiDung: String, bai: String, cauHoi: String = ""): String =
        v.lenh + "\nBài: " + bai + (if (cauHoi.isNotBlank()) "\nCâu hỏi: $cauHoi" else "") + "\n\n=== NỘI DUNG ===\n" + noiDung.take(60_000)

    fun khoa(v: Viec, noiDung: String, cauHoi: String = "") = v.name + ":" + (noiDung + "|" + cauHoi).hashCode().toString(16)

    /** Ôn lại cách quãng: sau 1, 3 và 7 ngày. */
    fun lichOn(tu: LocalDate): List<String> = listOf(1L, 3L, 7L).map { tu.plusDays(it).toString() }

    /** Trả lời bằng AI trong máy (Gemini Nano của hệ thống, hoặc gói mô hình đã tải); null nếu máy chưa có. */
    suspend fun trongMay(context: Context, heThong: String, cau: String): Pair<String, String>? {
        val app = context.applicationContext
        if (runCatching { SystemAi.status() }.getOrNull() == SystemAi.Status.AVAILABLE) {
            val r = runCatching { SystemAi.ask(cau.take(6000), heThong).lastOrNull() }.getOrNull()
            if (!r.isNullOrBlank()) return Prompt.clean(r) to "AI trên máy (hệ thống)"
        }
        val goi = listOf(ModelPack.PRO, ModelPack.BRAIN).firstOrNull { ModelPack.installed(app, it) } ?: return null
        LocalAi.newConversation()
        return try {
            LocalAi.ask(app, goi, cau.take(if (goi == ModelPack.PRO) 6000 else 3000), heThong, noThink = true).lastOrNull()
                ?.let { Prompt.clean(it) }?.takeIf { it.isNotBlank() }?.let { it to "AI trên máy" }
        } finally { LocalAi.newConversation() }
    }
}
