package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.Screen

/**
 * Bộ não PAOS (định tuyến) không trò chuyện được, nhưng hiểu lệnh thuộc loại nào. Khi máy chưa có mô hình trả lời
 * (Qwen3, Gemma, Nano) và chưa nối khóa API, nhãn của nó được đổi thành lời chỉ đường tới đúng ứng dụng trong PAOS.
 * Phần thuần để kiểm thử.
 */
object ChiDuong {
    private const val THEM_AI = " Muốn AI trả lời trực tiếp: nối một AI của bạn ở Kết nối của tôi, hoặc tải PAOS Brain lite ở Thiết bị và AI."

    fun theoNhan(nhan: String, q: String): HuongDan.Dap {
        val t = q.lowercase()
        fun co(vararg k: String) = k.any { t.contains(it) }
        return when {
            co("lịch", "lich", "họp", "hop ", "hẹn", "hen ") ->
                HuongDan.Dap("Việc về lịch: bật \"Cho đọc lịch\" ở tab Công cụ, mục Google trên điện thoại, để PAOS đọc lịch Google; thêm sự kiện bằng nút Thêm sự kiện.", Screen.TOOLS)
            co("thư", "mail", "gmail", "email") ->
                HuongDan.Dap("Việc về thư: PAOS mở Gmail cho bạn đọc và soạn (PAOS không tự gửi thư). Em mở tab Công cụ, mục Google trên điện thoại.", Screen.TOOLS)
            nhan == "codex" || co("word", "excel", "pdf", "powerpoint", "bảng tính", "tệp", "file") ->
                HuongDan.Dap("Việc về tệp, văn bản: mở Văn phòng hoặc Thư mục để chọn tệp trên máy hoặc Google Drive và mở bằng ứng dụng phù hợp." + THEM_AI, Screen.APPS)
            nhan == "antigravity" || co("ảnh", "hình", "chụp") ->
                HuongDan.Dap("Việc về ảnh: dùng Quét chữ để lấy chữ từ ảnh, hoặc Nạp tri thức để lưu tài liệu." + THEM_AI, Screen.SCAN)
            nhan == "copilot" ->
                HuongDan.Dap("Đây là việc kỹ thuật cần AI mạnh. Hãy nối khóa API của bạn (Claude, ChatGPT, Gemini hoặc DeepSeek) để PAOS làm giúp.", Screen.GUIDE_API)
            nhan == "claude" ->
                HuongDan.Dap("Việc này cần AI mạnh (nhiều bước, chuyên môn hoặc tài khoản). Bạn có thể ghi lại vào Việc hôm nay để nhắc, và nối một AI để PAOS làm giúp." + THEM_AI, Screen.GUIDE_API)
            else ->
                HuongDan.Dap("Em hiểu đây là câu hỏi cần AI trả lời. Máy mới có Bộ não PAOS (chỉ đường), chưa có AI trò chuyện." + THEM_AI, Screen.DEVICE)
        }
    }
}
