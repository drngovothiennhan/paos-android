package com.drtamphuc.aiteam.os.ai

import android.content.Context

/** Điều khoản và cảnh báo đã duyệt (docs/paos/KE-HOACH-PAOS-PHAT-HANH.md mục 1.1). Tăng [PHIEN_BAN] khi đổi nội dung để hỏi lại. */
object PhapLy {
    const val PHIEN_BAN = 1

    const val TIEU_DE = "Điều khoản sử dụng PAOS"
    const val NOI_DUNG = "• Khóa API và tài khoản AI là của chính bạn; bạn tự trả mọi chi phí và tự chịu trách nhiệm với thông tin bạn cung cấp cho các dịch vụ AI đó. Hãy đọc điều khoản của từng hãng AI.\n" +
        "• Khóa API chỉ lưu trong kho khóa an toàn của máy này, không gửi đến PAOS.\n" +
        "• Nội dung y khoa trong PAOS chỉ để tham khảo, học tập. KHÔNG dùng để chẩn đoán hay điều trị. Mọi quyết định về sức khỏe cần hỏi thầy thuốc.\n" +
        "• AI có thể sai; hãy tự kiểm tra thông tin quan trọng."

    /** Câu giới hạn nhúng vào lời nhắc hệ thống của mọi AI (trên máy và ngoài). */
    const val LOI_NHAC_Y_KHOA = "Không chẩn đoán, không kê đơn, không đưa liều thuốc riêng cho từng người; nội dung y khoa chỉ để tham khảo, học tập và phải theo nguồn đã nạp; khi người dùng hỏi về điều trị cá nhân, khuyên họ hỏi thầy thuốc."

    private fun prefs(c: Context) = c.getSharedPreferences("paos_phap_ly", Context.MODE_PRIVATE)
    fun daDongY(c: Context) = prefs(c).getInt("phien_ban", 0) >= PHIEN_BAN
    fun dongY(c: Context) { prefs(c).edit().putInt("phien_ban", PHIEN_BAN).putLong("luc", System.currentTimeMillis()).apply() }
}
