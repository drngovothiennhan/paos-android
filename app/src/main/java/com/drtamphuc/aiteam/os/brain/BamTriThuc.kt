package com.drtamphuc.aiteam.os.brain

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Trả lời bám tri thức: Bộ não PAOS chỉ trả lời và suy luận từ những gì đã nạp (gói .paos, kho tri thức).
 * Không có đoạn liên quan thì không đoán: hỏi người dùng xin phép tra trên mạng, đồng ý rồi mới tra.
 * Phần quyết định là Kotlin thuần để kiểm thử; phần mạng ở [TraMang].
 */
object BamTriThuc {
    private val CHAO = listOf("xin chào", "chào", "hello", "hi", "cảm ơn", "cam on", "ok", "oke", "được", "tạm biệt", "bye")

    /** Câu có vẻ hỏi kiến thức (cần tra tri thức), không phải chào hỏi hay lệnh quá ngắn. */
    fun laCauHoiKienThuc(q: String): Boolean {
        val t = q.trim().lowercase().trimEnd('.', '!', '?', ' ')
        if (t.split(Regex("\\s+")).size < 3) return false
        return CHAO.none { t == it }
    }

    /** Người dùng trả lời đồng ý cho việc tra mạng. */
    fun dongYTraMang(s: String): Boolean {
        val t = s.trim().lowercase().trimEnd('.', '!', ' ', ',')
        if (t in setOf("có", "co", "ok", "oke", "okay", "đồng ý", "dong y", "được", "duoc", "tra đi", "tra di", "tra", "vâng", "vang", "ừ", "uh", "yes", "y", "tìm", "tim")) return true
        // Lời đồng ý dài hơn: "cho phép tìm trên mạng", "ừ tra đi", "được, tìm giúp em". Câu dài hoặc có ý từ chối thì không tính.
        val k = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')
        if (k.split(Regex("\\s+")).size > 8) return false
        if (Regex("\\b(khong|khoi|thoi|dung|chua|no)\\b").containsMatchIn(k)) return false
        return Regex("(cho phep|dong y|cho tim|cho tra|tim di|tra di|tim giup|tra giup|tim tren mang|tra mang|tim mang|tra tren mang|\\b(duoc|ok|co|u|vang)\\b)").containsMatchIn(k)
    }

    fun hoiXinPhep(xung: String) =
        "Trong tri thức đã nạp, em chưa có thông tin về câu này nên em không đoán bừa. " +
            xung.replaceFirstChar { it.uppercase() } + " cho phép em tra trên mạng (Wikipedia) không? Chỉ câu hỏi này được gửi đi, không kèm dữ liệu cá nhân."

    /** Lời dặn cho mô hình: chỉ dựa vào tài liệu được đưa kèm. */
    fun heThong(xung: String, tenNguoi: String?) =
        "Bạn là PAOS, trợ lý của " + (if (!tenNguoi.isNullOrBlank()) tenNguoi else "người dùng") + ". Gọi người dùng là \"$xung\". " +
            "QUY TẮC BẮT BUỘC: chỉ trả lời và suy luận dựa trên phần \"Tài liệu\" kèm theo câu hỏi. " +
            "Không dùng kiến thức bên ngoài tài liệu, không bịa số liệu hay liều thuốc. " +
            "Ghi nguồn trong ngoặc vuông sau mỗi ý lấy từ tài liệu. " +
            "Nếu tài liệu không đủ để trả lời thì nói rõ phần nào chưa có. Trả lời tiếng Việt, ngắn gọn."

    private val DAU_HOI = listOf(
        "là gì", "la gi", "thế nào", "the nao", "tại sao", "tai sao", "vì sao", "vi sao", "bao nhiêu", "bao nhieu", "cách ", "cach ",
        "khi nào", "khi nao", "ở đâu", "o dau", "có phải", "co phai", "nghĩa là", "nghia la", "công dụng", "cong dung", "tác dụng", "tac dung",
        "liều", "lieu dung", "triệu chứng", "trieu chung", "điều trị", "dieu tri", "chủ trị", "chu tri", "giải thích", "giai thich", "so sánh", "so sanh",
        "phân biệt", "phan biet", "định nghĩa", "dinh nghia", "gồm những", "gom nhung", "ai là", "ai la", "là ai", "la ai",
    )

    /** Câu hỏi kiến thức rõ ràng (có dấu hỏi hoặc từ hỏi). Dùng khi máy chỉ có Bộ não PAOS: câu không rõ là hỏi thì để bộ định tuyến chỉ ứng dụng. */
    fun laCauHoiRo(q: String): Boolean {
        val t = " " + q.trim().lowercase() + " "
        return laCauHoiKienThuc(q) && (t.trimEnd().endsWith("?") || DAU_HOI.any { t.contains(it) })
    }

    /**
     * Trả lời không cần mô hình viết chữ (máy chỉ có Bộ não PAOS định tuyến): trích tối đa [toiDa] câu sát câu hỏi nhất
     * từ tài liệu dạng "[nguồn] nội dung" (mỗi khối cách nhau dòng trống), giữ nguồn. Rỗng nếu không câu nào khớp.
     */
    fun trichCau(q: String, taiLieu: String, toiDa: Int = 3): String {
        fun tu(s: String) = com.drtamphuc.aiteam.os.ai.SkillPack.fold(s.lowercase()).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 && it !in TU_DUNG }.toSet()
        val hoi = tu(q)
        if (hoi.isEmpty()) return ""
        data class Cau(val text: String, val nguon: String, val diem: Int, val thuTu: Int)
        val cau = mutableListOf<Cau>()
        taiLieu.split(Regex("\\n\\s*\\n")).forEach { khoi ->
            val k = khoi.trim()
            val m = Regex("^\\[([^\\]]{1,120})]\\s*").find(k)
            val nguon = m?.groupValues?.get(1).orEmpty()
            val than = if (m != null) k.substring(m.range.last + 1) else k.substringAfter(":\n", k)
            than.split(Regex("(?<=[.!?;])\\s+|\\n+")).map { it.trim() }.filter { it.length >= 25 }.forEach { c ->
                cau += Cau(c.take(400), nguon, hoi.count(tu(c)::contains), cau.size)
            }
        }
        val chon = cau.filter { it.diem >= minOf(2, hoi.size) }.sortedByDescending { it.diem }.distinctBy { it.text.lowercase() }.take(toiDa).sortedBy { it.thuTu }
        return chon.joinToString("\n") { "• " + it.text + if (it.nguon.isNotBlank()) " [${it.nguon}]" else "" }
    }

    private val TU_DUNG = setOf("la", "va", "cua", "co", "cho", "cac", "nhung", "nay", "duoc", "trong", "voi", "khong", "mot", "em", "sep", "gi", "nao", "the", "hay", "giup", "toi", "ban", "thi", "nhu")

    fun lopTaiLieuWeb(web: String, q: String) =
        "Tài liệu (tra trên mạng theo yêu cầu của người dùng, chưa kiểm chứng; nói rõ đây là thông tin từ mạng):\n$web\n\nCâu hỏi: $q"
}

/** Tra mạng có xin phép: Wikipedia tiếng Việt, không cần khóa. Gọi trên luồng nền. */
object TraMang {
    private fun get(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "PAOS/1.0 (tra-cuu-co-xin-phep)")
        return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
    }

    /** Dòng tiêu đề + đoạn mở đầu của kết quả đầu tiên, dạng "[Wikipedia: Tiêu đề] nội dung"; null nếu không có. */
    fun doc(jsonTimKiem: String, jsonTrich: (String) -> String?): String? {
        val ds = JSONObject(jsonTimKiem).optJSONObject("query")?.optJSONArray("search") ?: return null
        for (i in 0 until minOf(2, ds.length())) {
            val tieuDe = ds.getJSONObject(i).optString("title")
            val nd = jsonTrich(tieuDe)?.trim().orEmpty()
            if (nd.length >= 40) return "[Wikipedia: $tieuDe] " + nd.take(1500)
        }
        return null
    }

    /** Bỏ phần hỏi ("là gì", "cho em biết", "?"...) để Wikipedia tìm đúng chủ đề. */
    fun tuKhoa(cauHoi: String): String {
        var t = cauHoi.trim().trimEnd('?', '.', '!', ' ')
        val bo = listOf("cho tôi biết", "cho em biết", "cho mình biết", "giải thích", "hãy cho biết", "bạn biết gì về", "tìm hiểu về", "tra giúp", "tìm giúp",
            "là gì", "là ai", "là như thế nào", "như thế nào", "thế nào", "nghĩa là gì", "có nghĩa là gì", "ở đâu", "khi nào", "tại sao", "vì sao", "bao nhiêu")
        for (x in bo) t = t.replace(Regex("(?i)" + Regex.escape(x)), " ")
        return t.replace(Regex("\\s+"), " ").trim().ifBlank { cauHoi.trim() }
    }

    private fun timO(base: String, k: String): String? {
        val q = URLEncoder.encode(k.take(200), "UTF-8")
        val tim = get(base + "action=query&list=search&srlimit=3&srsearch=$q")
        return doc(tim) { tieuDe ->
            val t = URLEncoder.encode(tieuDe, "UTF-8")
            val j = JSONObject(get(base + "action=query&prop=extracts&exintro=1&explaintext=1&redirects=1&titles=$t"))
            val pages = j.optJSONObject("query")?.optJSONObject("pages")
            pages?.keys()?.asSequence()?.firstOrNull()?.let { pages.getJSONObject(it).optString("extract") }
        }
    }

    /** Wikipedia tiếng Việt theo từ khóa, rồi theo nguyên câu; không có thì thử Wikipedia tiếng Anh. */
    fun tim(cauHoi: String): String? = runCatching {
        val vi = "https://vi.wikipedia.org/w/api.php?format=json&"
        val k = tuKhoa(cauHoi)
        runCatching { timO(vi, k) }.getOrNull()
            ?: (if (k != cauHoi.trim()) runCatching { timO(vi, cauHoi) }.getOrNull() else null)
            ?: runCatching { timO("https://en.wikipedia.org/w/api.php?format=json&", k) }.getOrNull()
    }.getOrNull()
}
