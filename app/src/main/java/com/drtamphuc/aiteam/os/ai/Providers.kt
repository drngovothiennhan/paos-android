package com.drtamphuc.aiteam.os.ai

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gọi trực tiếp AI ngoài bằng khóa API do CHÍNH người dùng tạo và tự trả phí (không qua máy chủ của PAOS).
 * Phần dựng/đọc JSON là thuần Kotlin để kiểm thử; [hoi] chỉ làm việc mạng.
 */
object Providers {
    enum class Kieu { OPENAI, ANTHROPIC, GEMINI }

    /** [modelMacDinh] chỉ là gợi ý ban đầu; người dùng sửa được vì tên model của hãng đổi theo thời gian. */
    enum class Nha(val id: String, val ten: String, val kieu: Kieu, val diaChi: String, val modelMacDinh: String) {
        CLAUDE("claude", "Claude (Anthropic)", Kieu.ANTHROPIC, "https://api.anthropic.com/v1/messages", "claude-sonnet-5-5"),
        OPENAI("openai", "ChatGPT (OpenAI)", Kieu.OPENAI, "https://api.openai.com/v1/chat/completions", "gpt-6-luna"),
        GEMINI("gemini", "Gemini (Google)", Kieu.GEMINI, "https://generativelanguage.googleapis.com/v1beta/models/", "gemini-3.8-flash"),
        DEEPSEEK("deepseek", "DeepSeek", Kieu.OPENAI, "https://api.deepseek.com/chat/completions", "deepseek-flash");

        companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } }
    }

    class YeuCau(val url: String, val header: Map<String, String>, val body: String)

    /** Một lượt hỏi–đáp trước đó (để AI nhớ ngữ cảnh). */
    data class Luot(val hoi: String, val dap: String)

    /** Ảnh gửi kèm (JPEG/PNG), đã thu nhỏ. */
    class Anh(val mime: String, val bytes: ByteArray) {
        val base64: String get() = java.util.Base64.getEncoder().encodeToString(bytes)
    }

    /**
     * [lichSu]: các lượt trước (cũ → mới). [anh]: ảnh gửi kèm (chỉ hãng đọc được ảnh, xem [docAnh]).
     * [traMang]: Gemini tra Google rồi trả lời kèm nguồn (chỉ Gemini).
     */
    fun dung(
        nha: Nha, model: String, system: String, cauHoi: String, khoa: String,
        lichSu: List<Luot> = emptyList(), anh: Anh? = null, traMang: Boolean = false, nhanh: Boolean = false,
    ): YeuCau = when (nha.kieu) {
        Kieu.OPENAI -> YeuCau(
            nha.diaChi, mapOf("Authorization" to "Bearer $khoa", "Content-Type" to "application/json"),
            JSONObject().put("model", model).put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", system))
                lichSu.forEach { put(JSONObject().put("role", "user").put("content", it.hoi)); put(JSONObject().put("role", "assistant").put("content", it.dap)) }
                put(JSONObject().put("role", "user").put("content",
                    if (anh == null || !docAnh(nha)) cauHoi
                    else JSONArray().put(JSONObject().put("type", "text").put("text", cauHoi))
                        .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:${anh.mime};base64,${anh.base64}")))))
            }).toString(),
        )
        Kieu.ANTHROPIC -> YeuCau(
            nha.diaChi, mapOf("x-api-key" to khoa, "anthropic-version" to "2023-06-01", "Content-Type" to "application/json"),
            JSONObject().put("model", model).put("max_tokens", 8000).put("system", system)
                .put("messages", JSONArray().apply {
                    lichSu.forEach { put(JSONObject().put("role", "user").put("content", it.hoi)); put(JSONObject().put("role", "assistant").put("content", it.dap)) }
                    put(JSONObject().put("role", "user").put("content",
                        if (anh == null) cauHoi
                        else JSONArray().put(JSONObject().put("type", "image").put("source", JSONObject().put("type", "base64").put("media_type", anh.mime).put("data", anh.base64)))
                            .put(JSONObject().put("type", "text").put("text", cauHoi))))
                }).toString(),
        )
        Kieu.GEMINI -> YeuCau(
            nha.diaChi + java.net.URLEncoder.encode(model, "UTF-8") + ":generateContent",
            mapOf("x-goog-api-key" to khoa, "Content-Type" to "application/json"),
            JSONObject()
                .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                .put("contents", JSONArray().apply {
                    lichSu.forEach {
                        put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", it.hoi))))
                        put(JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", it.dap))))
                    }
                    put(JSONObject().put("role", "user").put("parts", JSONArray().apply {
                        anh?.let { put(JSONObject().put("inline_data", JSONObject().put("mime_type", it.mime).put("data", it.base64))) }
                        put(JSONObject().put("text", cauHoi))
                    }))
                })
                // Câu nhanh không cần nghĩ lâu; Gemini 3.8 mặc định nghĩ mức vừa.
                .apply { if (nhanh && model.startsWith("gemini-3.8")) put("generationConfig", JSONObject().put("thinkingConfig", JSONObject().put("thinkingLevel", "low"))) }
                .apply { if (traMang) put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject()))) }
                .toString(),
        )
    }

    /** Hãng đọc được ảnh gửi kèm (DeepSeek hiện chỉ nhận chữ). */
    fun docAnh(nha: Nha) = nha != Nha.DEEPSEEK

    /** Lấy chữ trả lời; ném IllegalStateException kèm lý do hãng báo nếu là lỗi. */
    fun doc(nha: Nha, json: String): String {
        val j = JSONObject(json)
        j.optJSONObject("error")?.let { throw IllegalStateException(it.optString("message", "Hãng AI báo lỗi")) }
        val text = when (nha.kieu) {
            Kieu.OPENAI -> j.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            Kieu.ANTHROPIC -> j.optJSONArray("content")?.let { a -> (0 until a.length()).joinToString("") { a.optJSONObject(it)?.optString("text").orEmpty() } }
            Kieu.GEMINI -> j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                ?.let { a -> (0 until a.length()).joinToString("") { a.optJSONObject(it)?.optString("text").orEmpty() } }
        }
        val chu = text?.trim().orEmpty().ifBlank { throw IllegalStateException("Hãng AI không trả nội dung") }
        // Gemini tra Google: kèm nguồn đã dùng (tối đa 5) để người dùng tự kiểm.
        val nguon = if (nha.kieu == Kieu.GEMINI) j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("groundingMetadata")
            ?.optJSONArray("groundingChunks")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optJSONObject("web") }
                .mapNotNull { w -> w.optString("uri").takeIf { it.startsWith("http") }?.let { (w.optString("title").ifBlank { it }) to it } }
                .distinctBy { it.second }.take(5) }.orEmpty() else emptyList()
        return if (nguon.isEmpty()) chu else chu + "\n\nNguồn:\n" + nguon.joinToString("\n") { (t, u) -> "- [$t]($u)" }
    }

    /** Lỗi hãng trả về, kèm mã để biết nên chờ, đổi mô hình hay thay khóa. */
    class LoiHang(val ma: Int, loi: String) : IllegalStateException(loi)

    /** Nói rõ vì sao chưa gọi được, kèm lời hãng báo, để người dùng biết phải làm gì. */
    fun lyDo(nha: Nha, ma: Int, loiHang: String?): String {
        val ten = nha.ten.substringBefore(" ("); val goc = loiHang?.replace(Regex("(AIza|AQ\\.|sk-)[0-9A-Za-z_-]+"), "…")?.trim()?.take(140)?.let { " ($it)" }.orEmpty()
        return when {
            ma == 429 -> "Khóa $ten đã hết lượt dùng lúc này, chờ một lát rồi hỏi lại$goc"
            ma == 401 || ma == 403 || (ma == 400 && loiHang.orEmpty().contains("api key", true)) -> "$ten từ chối khóa này. Khóa mới tạo cần chờ khoảng một phút; vẫn vậy thì tạo khóa khác$goc"
            ma == 404 -> "$ten không còn mô hình đang chọn, vào Kết nối của tôi để đổi$goc"
            ma >= 500 -> "$ten đang quá tải, bạn hỏi lại sau ít phút$goc"
            else -> "$ten báo lỗi mã $ma$goc"
        }
    }

    /** Chạy trên luồng nền. Khóa nằm trong header, không bao giờ ghi nhật ký. */
    fun hoi(
        nha: Nha, model: String, system: String, cauHoi: String, khoa: String,
        lichSu: List<Luot> = emptyList(), anh: Anh? = null, traMang: Boolean = false, nhanh: Boolean = false, cho: Int = 90_000,
    ): String {
        val r = dung(nha, model, system, cauHoi, khoa, lichSu, anh, traMang, nhanh)
        val c = URL(r.url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 10_000; c.readTimeout = cho; c.doOutput = true
            r.header.forEach { (k, v) -> c.setRequestProperty(k, v) }
            val gui = r.body.toByteArray(Charsets.UTF_8)
            c.outputStream.use { it.write(gui) }
            com.drtamphuc.aiteam.os.data.NhatKyGui.ghi(nha.ten, if (anh != null) "Câu hỏi kèm ảnh" else "Câu hỏi và nội dung liên quan", gui.size.toLong())
            val code = c.responseCode
            val body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code >= 400) {
                val why = runCatching { doc(nha, body) }.exceptionOrNull()?.message
                throw LoiHang(code, lyDo(nha, code, why))
            }
            return doc(nha, body)
        } finally { c.disconnect() }
    }
}
