package com.drtamphuc.aiteam.os.data

import org.json.JSONObject

/**
 * Nhãn trạng thái việc AI Team có lý do (hợp đồng chống treo máy chủ 20/12): `trangThai`, `lyDo`, `nhipAt`, `hanChot`.
 * Việc chờ có lý do (Chờ hạn mức, Tạm dừng, Chờ Sếp duyệt) không đếm giờ; "Cần thử lại" luôn kèm lý do máy chủ ghi.
 * Máy chủ cũ chưa có `trangThai` → trả null để nơi gọi dùng nhãn cũ theo `status`.
 */
object TrangThaiViec {
    /** Quá ngưỡng này không có nhịp sống thì báo đang chờ máy chủ, chưa kết luận lỗi trước hạn chốt. */
    const val MAT_NHIP_MS = 30_000L
    const val DAI_LY_DO = 90

    fun gon(lyDo: String, toiDa: Int = DAI_LY_DO): String {
        val s = lyDo.replace(Regex("\\s+"), " ").trim()
        return if (s.length <= toiDa) s else s.take(toiDa - 1).trimEnd() + "…"
    }

    private fun kem(nhan: String, lyDo: String) = if (lyDo.isBlank()) nhan else "$nhan: ${gon(lyDo)}"

    /**
     * [lech] = đồng hồ máy chủ − đồng hồ máy (ms) nếu biết, để so `nhipAt` theo giờ máy chủ.
     * Trả null khi không có `trangThai` (máy chủ cũ), việc chạy/xong bình thường, hoặc mã lạ: nơi gọi dùng nhãn cũ.
     */
    fun nhan(trangThai: String, lyDo: String, nhipAt: Long, now: Long, lech: Long = 0L): String? = when (trangThai.trim()) {
        "cho-han-muc" -> kem("Chờ hạn mức", lyDo)
        "tam-dung" -> kem("Tạm dừng", lyDo)
        "cho-sep" -> kem("Chờ Sếp duyệt", lyDo)
        "can-thu-lai" -> kem("Cần thử lại", lyDo.ifBlank { "máy chủ chưa ghi lý do" })
        // Đang chạy bình thường, xong, nháp: giữ nhãn cũ theo status (Đang làm / Đang chờ / Xong) để không đổi thói quen đọc.
        "dang-xu-ly" -> if (nhipAt > 0 && (now + lech) - nhipAt > MAT_NHIP_MS) "Đang chờ máy chủ phản hồi…" else null
        "da-huy" -> "Đã huỷ"
        else -> null
    }

    fun nhan(o: JSONObject?, now: Long = System.currentTimeMillis(), lech: Long = 0L): String? {
        if (o == null) return null
        val tt = o.optString("trangThai").takeUnless { it == "null" }.orEmpty()
        val lyDo = o.optString("lyDo").takeUnless { it == "null" }.orEmpty()
        return nhan(tt, lyDo, o.optLong("nhipAt", 0L), now, lech) ?: CHUA_LAM.takeIf { chuaLam(o) }
    }

    const val CHUA_LAM = "Chưa làm được"
    // Chỉ xét câu mở đầu và chỉ lời AI nói về việc của mình: "không có thư mới" vẫn là việc đã xong.
    private val TU_NHAN = Regex("""^(?:dạ[, ]*)?(?:(?:sếp|bạn|anh|chị)[, ]+)?(?:hiện |hiện tại )?(?:em |tôi |mình )?(?:chưa|không) (?:thể (?:gửi|làm|thực hiện|hoàn thành|mở|tạo|truy cập|kết nối|đăng|đặt|tải)|(?:gửi|làm|thực hiện|hoàn thành|mở|tạo|truy cập|kết nối|đăng|đặt|tải)\b[^.!?\n]{0,40}được)""", RegexOption.IGNORE_CASE)

    /** Máy chủ ghi done nhưng AI mở đầu bằng "em chưa gửi được…" và không có tệp kết quả: việc chưa làm được. */
    fun chuaLam(o: JSONObject): Boolean = o.optString("status") == "done" && (o.optJSONArray("files")?.length() ?: 0) == 0 &&
        TU_NHAN.containsMatchIn(o.optString("report").trimStart().take(300))

    /** Máy chủ đã có chống treo (tự chốt "Cần thử lại" đúng hạn): app không tự đoán "chạy quá 2 giờ là treo". */
    fun coChongTreo(o: JSONObject?) = o != null && (o.has("trangThai") || o.has("nhipAt"))

    private val TU_DONG = Regex("""^\s*(?:Bản tin buổi sáng\b|Còn \d+ ngày:|Hạn [^\n]{0,30}?\d{1,2}/\d{1,2}:|KHẨN:|QUÁ HẠN|Nguy cơ trễ:|Nhắc việc \d{1,2}:\d{2}|Chấm bài cho AI trên máy\b|\[Trách nhiệm\b)""")

    /** Tin máy chủ tự tạo (nhắc hạn, bản tin sáng…), cùng luật với core/viec-loi.js: không phải việc đã giao nên không được ghi "Xong". */
    fun laTuDong(lenh: String) = TU_DONG.containsMatchIn(lenh)

    private val TEN_AI = Regex("^(?:ChatGPT|Claude|Copilot|Antigravity|Gemini|DeepSeek|Codex|Grok|Qwen)[^:…]{0,24}?[ :]+(?=(?:đang|đã|sẽ|chuẩn bị)\\b)", RegexOption.IGNORE_CASE)
    /** Bước đang làm, bỏ tên AI: người dùng chỉ cần biết việc tới đâu, không cần biết ai làm. */
    fun pha(p: String): String = if (p == "null") "" else p.trim().replace(TEN_AI, "").replaceFirstChar { it.uppercase() }

    /** Thông báo về bài máy tự học, tự chấm: chuyện nội bộ, không đưa lên hộp thông báo hay thanh trạng thái. */
    @JvmStatic fun tinNoiBo(tieu: String) = Regex("(^|: )Chấm bài cho AI trên máy\\b").containsMatchIn(tieu)

    /** Việc cần Sếp để ý (hiện nổi bật): cần thử lại hoặc đang chờ có lý do. */
    fun canChuY(trangThai: String) = trangThai in setOf("can-thu-lai", "cho-han-muc", "tam-dung", "cho-sep")
}
