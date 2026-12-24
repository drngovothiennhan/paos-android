package com.drtamphuc.aiteam.os.brain



/** Bước hợp lý kế tiếp sau một câu trả lời, để người dùng chạm là làm tiếp. Tính trên máy, không gọi AI. */
object BuocTiep {
    /** [ngay]: câu máy tự trả lời được, không cần gửi AI. */
    data class Buoc(val nhan: String, val lenh: String, val ngay: Boolean = false)

    /** Hỏi nhanh trong ngày (lịch, thời tiết, lời nhắc): mời đúng câu người ta hay hỏi kế. */
    fun hoiNhanh(hoi: String, dap: String, nay: java.time.LocalDate = java.time.LocalDate.now()): List<Buoc> {
        if (dap.isBlank() || dap.startsWith("⚠")) return emptyList()
        val q = " " + CachLam.khongDau(hoi).replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        val lich = Buoc("Ngày mai có gì?", "Ngày mai tôi có lịch gì?", true)
        val nhac = Buoc("Đang nhắc gì?", "Đang nhắc tôi những gì?", true)
        val n = HoiNhanh.ngayHoi(hoi, nay)
        return when {
            dap.startsWith("Em sẽ nhắc") || dap.startsWith("Em nhớ rồi") || dap.startsWith("Em huỷ rồi") || dap.startsWith("Em thôi nhắc") -> listOf(nhac)
            n == nay -> listOf(lich, nhac)
            n != null -> listOf(nhac)
            " thoi tiet " in q && " mai " !in q -> listOf(Buoc("Ngày mai thế nào?", "Thời tiết ngày mai thế nào?", true))
            else -> emptyList()
        }
    }

    /** Gợi ý cho câu trả lời làm trên máy: bỏ những bước chỉ AI Team làm được. */
    fun trenMay(hoi: String, dap: String): List<Buoc> = hoiNhanh(hoi, dap).ifEmpty {
        if (dap.startsWith("✓") || dap.startsWith("↗") || dap.startsWith("Việc này cần") || dap.startsWith("Em chưa") || dap.startsWith("Kho trên máy chưa")) emptyList()
        else goiY(hoi, dap, emptyList()).filterNot { it.nhan == "Nhắc tôi theo kế hoạch" }
    }

    fun goiY(hoi: String, dap: String, tep: List<String>): List<Buoc> {
        if (dap.isBlank() || dap.startsWith("⚠") || dap.length < 40) return emptyList()
        // Em vừa đặt hay huỷ nhắc thì xong rồi, không phải bài để viết lại.
        if (tep.isEmpty() && Regex("^(Em (giữ|huỷ|hủy|nhớ|nghỉ|bật|tắt|đang nhắc|để)|Hiện em) ?").containsMatchIn(dap)) return emptyList()
        val q = " " + CachLam.khongDau(hoi).replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        fun co(vararg t: String) = t.any { " $it " in q }
        // Chuyện sức khoẻ của người thật thì không mời học tiếp.
        if (co("tung cau", "toi bi", "em bi", "con toi", "me toi", "ba toi", "ke don", "uong thuoc", "cap cuu")) return emptyList()
        // Điểm tin, thư, thông báo không phải bài học: đừng mời đố và làm thẻ.
        if (co("mang xa hoi", "mail", "email moi", "thong bao", "tin nhan moi", "hom nay toi", "tuan nay cua toi", "tuan qua cua toi", "tuan nay toi")) return emptyList()
        return when {
            co("ke hoach", "len lich", "lo trinh") && co("on", "hoc", "thi") -> listOf(
                Buoc("Nhắc tôi theo kế hoạch", "Đặt lời nhắc cho từng ngày trong kế hoạch vừa lập, mỗi ngày một lời nhắc lúc 19:00."),
                Buoc("Bắt đầu ngày 1", "Bắt đầu ngày 1 của kế hoạch: tóm các ý phải nhớ, rồi hỏi tôi từng câu một."),
            )
            co("trac nghiem", "cau hoi on", "de on", "bo de") -> listOf(
                Buoc("Hỏi tôi từng câu", "Hỏi tôi từng câu trong bộ vừa rồi, chờ tôi trả lời rồi mới chấm và giải thích."),
                Buoc("Thêm 5 câu khó hơn", "Thêm 5 câu khó hơn cùng chủ đề, có đáp án và giải thích ngắn."),
            )
            co("tom tat", "y chinh", "on nhanh", "tong hop") -> listOf(
                Buoc("Đố tôi 5 câu", "Đố tôi 5 câu ngắn từ phần vừa rồi, hỏi từng câu một, chấm theo ý chứ không bắt đúng từng chữ."),
                Buoc("Làm thẻ ghi nhớ", "Làm 10 thẻ ghi nhớ hỏi và đáp từ phần vừa rồi, trình bày bảng."),
            )
            co("la gi", "giai thich", "phan biet", "so sanh", "o dau", "the nao", "tai sao", "vi sao", "trieu chung", "phap tri", "cong dung") -> listOf(
                Buoc("Dễ hiểu hơn", "Giải thích lại phần vừa rồi thật dễ hiểu, kèm một ví dụ."),
                Buoc("Đố tôi 3 câu", "Đố tôi 3 câu ngắn về phần vừa rồi, hỏi từng câu một, chấm theo ý chứ không bắt đúng từng chữ."),
            )
            co("soan", "viet", "nhap", "email", "thu", "tin nhan", "don xin") -> listOf(
                Buoc("Ngắn hơn", "Viết lại bản vừa rồi ngắn hơn, giữ đủ ý."),
                Buoc("Trang trọng hơn", "Viết lại bản vừa rồi trang trọng hơn."),
            )
            tep.any { it.endsWith(".docx", true) || it.endsWith(".pdf", true) || it.endsWith(".pptx", true) } -> listOf(
                Buoc("Tóm 5 ý chính", "Tóm 5 ý chính của tệp vừa tạo."),
            )
            else -> emptyList()
        }
    }
}
