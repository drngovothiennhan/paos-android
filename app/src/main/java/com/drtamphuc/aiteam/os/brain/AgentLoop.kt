package com.drtamphuc.aiteam.os.brain

/** Quy tắc vòng lặp cho công cụ đọc: chỉ trả dữ liệu về mô hình để viết câu trả lời tự nhiên. */
object AgentLoop {
    val CONG_CU_DOC = setOf("tim_tri_thuc", "xem_viec", "tim_ghi_chu", "xem_lich", "doc_thong_bao")

    fun canTongHop(tenCongCu: String): Boolean = tenCongCu in CONG_CU_DOC

    fun loiNhacTongHop(cauHoi: String, ketQua: String): String =
        "Dựa trên dữ liệu vừa tra được dưới đây, hãy trả lời tự nhiên, ngắn gọn và nêu nguồn nếu có. " +
            "Nếu không có dữ liệu thì nói rõ là chưa tìm thấy; không tự thêm thông tin.\n" +
            "Câu hỏi: ${cauHoi.take(1000)}\nDữ liệu: ${ketQua.take(6000)}"
}
