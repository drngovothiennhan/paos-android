package com.drtamphuc.aiteam.os.ai

import com.drtamphuc.aiteam.os.data.Memory
import com.drtamphuc.aiteam.os.data.Task

/** Lời dặn cho mô hình trên máy. Thuần Kotlin để kiểm thử được. */
object Prompt {
    private const val MAX_MEMORIES = 3
    private const val MAX_MEMORY_CHARS = 600
    private const val MAX_GUIDE_CHARS = 2400

    /** Câu gửi mô hình: kèm đoạn hướng dẫn/tài liệu liên quan lấy từ gói kỹ năng trong máy. */
    fun withSources(question: String, pack: SkillPack?, budget: Int, xung: String = "sếp"): String {
        val ctx = pack?.context(question, budget).orEmpty()
        return if (ctx.isBlank()) question else "Tài liệu liên quan (trích từ kho của $xung, dùng khi đúng chủ đề và ghi nguồn trong ngoặc vuông):\n$ctx\n\nCâu hỏi của $xung: $question"
    }

    /** [nguoi]: null = máy của chủ (sếp Nhân); khác null = người dùng ngoài, "" khi chưa biết tên. */
    fun system(memories: List<Memory>, tasks: List<Task>, question: String, guide: String? = null, nguoi: String? = null): String = buildString {
        val x = if (nguoi == null) "sếp" else "bạn"
        if (!guide.isNullOrBlank()) append(guide.take(MAX_GUIDE_CHARS)) else {
            append(if (nguoi == null) "Bạn là trợ lý cá nhân của sếp Nhân, bác sĩ và giảng viên Y học cổ truyền. "
                else "Bạn là PAOS, trợ lý cá nhân trên điện thoại" + (if (nguoi.isNotBlank()) " của $nguoi" else "") + ". Gọi người dùng là \"bạn\". ")
            append("Trả lời tiếng Việt, ngắn, dễ hiểu. Không bịa liều thuốc hay số liệu; không chắc thì nói không chắc. ")
            append("Bạn chạy trên điện thoại, không có Internet và không tự gửi tin hay thao tác gì.")
        }
        append("\n\n").append(PhanLuong.loiDanAi())
        // Ghi nhớ đã duyệt là của chủ máy: người dùng khác (bản chuẩn) không được thấy.
        val related = if (nguoi != null) emptyList() else relevant(memories, question)
        if (related.isNotEmpty()) {
            append("\n\nGhi nhớ $x đã duyệt (dùng khi liên quan, ghi rõ là theo ghi nhớ):")
            related.forEach { append("\n- ${it.source}" + it.savedAt.take(10).let { d -> if (d.isBlank()) "" else " (ghi ngày $d)" } + ": ${it.text.take(MAX_MEMORY_CHARS)}") }
            if (related.groupBy { it.source }.any { (_, ds) -> ds.size >= 2 && ds.map { it.text.trim() }.distinct().size >= 2 })
                append("\nCó ghi nhớ cùng loại có thể mâu thuẫn nhau: nêu rõ mâu thuẫn (kèm ngày), ưu tiên bản mới hơn nhưng hỏi lại $x xác nhận trước khi dùng.")
        }
        if (tasks.isNotEmpty()) {
            append("\n\nViệc đang mở của $x:")
            tasks.take(5).forEach { append("\n- ${it.title} (hạn ${it.due})") }
        }
    }

    /** Bản chưa lọc: chỉ bỏ phần suy nghĩ <think>, giữ dòng @@CC để bộ gọi công cụ đọc. */
    fun raw(text: String): String {
        val closed = text.replace(Regex("(?s)<think>.*?</think>"), "")
        val open = closed.indexOf("<think>")
        return (if (open >= 0) closed.substring(0, open) else closed).trim()
    }

    /** Qwen3 mặc định "nghĩ" trước khi trả lời; tắt để trả lời nhanh. */
    fun forSmall(question: String) = "$question /no_think"

    /** Bỏ phần suy nghĩ <think>…</think> (kể cả khi đang chạy dở) khỏi câu trả lời. */
    fun clean(text: String): String {
        val closed = text.replace(Regex("(?s)<think>.*?</think>"), "")
        val open = closed.indexOf("<think>")
        return stripDirectives((if (open >= 0) closed.substring(0, open) else closed).trim())
    }

    /**
     * Bỏ các dòng lệnh nội bộ của đội AI trên máy chủ (@@HAN {...}, @@YSEP ...) mà mô hình nhỏ bắt chước từ hướng dẫn.
     * Ở app riêng tư không có máy chủ xử lý nên chúng chỉ là ký tự khó hiểu. Cũng bỏ dòng đang gõ dở ("@@HA").
     */
    fun stripDirectives(text: String): String {
        var t = text.replace(Regex("(?m)^[ \\t]*@@[A-Za-z_]*.*(\\n|$)"), "")
        t = t.replace(Regex("@@[A-Za-z_]+\\s*\\{[^}]*\\}?"), "")
        t = t.replace(Regex("@@[A-Za-z_]*\\s*$"), "")
        return t.replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    /** Chọn ghi nhớ có nhiều từ trùng với câu hỏi nhất. */
    fun relevant(memories: List<Memory>, question: String): List<Memory> {
        val words = tokens(question)
        if (words.isEmpty()) return emptyList()
        return memories.map { it to tokens(it.source + " " + it.text).count(words::contains) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(MAX_MEMORIES)
            .map { it.first }
    }

    private fun tokens(s: String): Set<String> =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }.toSet()
}
