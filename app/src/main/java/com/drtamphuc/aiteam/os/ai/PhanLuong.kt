package com.drtamphuc.aiteam.os.ai

/**
 * Bảng phân luồng duy nhất: việc nào làm trên điện thoại, việc nào AI trên máy làm trước rồi mới nhờ máy ảo,
 * việc nào máy ảo (AI Team) điều phối. Sếp chốt 19/12/2026: khai thác AI local triệt để; máy chủ chỉ sửa khi người
 * dùng yêu cầu hoặc khi AI local tự đánh giá chưa đạt. AI local (PAOS Brain) cập nhật và huấn luyện liên tục qua
 * kênh cập nhật mô hình, nên việc trong nhóm [Noi.MAY_TRUOC] sẽ dần ở lại trên máy nhiều hơn.
 */
object PhanLuong {
    enum class Noi(val nhan: String) {
        /** Chỉ trên điện thoại: không cần mạng. */
        MAY("Trên máy"),
        /** AI trên máy làm trước; chưa đạt hoặc người dùng yêu cầu thì nhờ máy ảo sửa. */
        MAY_TRUOC("Trên máy trước, máy ảo khi chưa đạt"),
        /** Máy ảo điều phối (việc nặng, cần chạy lâu, cần công cụ, cần ở lại phòng họp). */
        MAY_AO("Máy ảo điều phối"),
    }

    data class Viec(val ma: String, val ten: String, val noi: Noi, val trenMay: String, val mayAo: String)

    val BANG: List<Viec> = listOf(
        Viec("nhac", "Nhắc việc, báo thức, lịch hẹn", Noi.MAY, "WorkManager, thông báo; chạy cả khi mất mạng", "Không dùng"),
        Viec("lich", "Đọc Lịch Google, họp sắp tới", Noi.MAY, "Đọc lịch trên máy (CalendarContract), không gửi lịch đi", "Không dùng"),
        Viec("goi_y_viec", "Việc gợi ý từ tin nhắn, thư", Noi.MAY, "Luật chữ trên máy, nội dung tin không rời máy", "Không dùng"),
        Viec("loc_tim", "Lọc, tìm việc và ghi chú", Noi.MAY, "Cơ sở dữ liệu trên máy", "Không dùng"),
        Viec("mo_app", "Mở ứng dụng, lệnh điều khiển ngắn", Noi.MAY, "Bộ hiểu lệnh trên máy", "Không dùng"),
        Viec("giong_nhan", "Nghe giọng nói thành chữ", Noi.MAY, "Bộ nhận giọng của điện thoại", "Không dùng"),
        Viec("ocr", "Quét chữ trong ảnh (OCR)", Noi.MAY_TRUOC, "ML Kit; ảnh không rời máy", "Tesseract tiếng Việt khi mất dấu hoặc tin cậy dưới 75%"),
        Viec("doc_to", "Đọc to (TTS)", Noi.MAY_TRUOC, "Giọng Việt của máy", "Giọng Việt máy chủ khi máy không có giọng Việt"),
        Viec("hoi_nhanh", "Trò chuyện ngắn, hỏi cách dùng PAOS, thao tác trên máy", Noi.MAY, "PAOS Brain: ghi chú, việc, lịch, giờ, tính, mở màn, bản đồ tính năng", "Không dùng"),
        Viec("tri_tue", "Soạn thảo, tóm tắt, giải thích, dịch, kiến thức chuyên môn, tư vấn", Noi.MAY_AO, "Chỉ làm tạm khi không có AI Team (mất mạng, AI Team bận, chưa nối máy chủ, hết lượt)", "AI Team chọn AI phù hợp rồi trả kết quả về PAOS"),
        Viec("dinh_tuyen", "Chọn AI cho việc lớn", Noi.MAY_TRUOC, "PAOS Brain chọn nhãn trên máy", "Máy chủ áp luật cứng (y khoa chỉ Claude…), tự chọn khi máy không trả lời"),
        Viec("ghi_am", "Ghi âm họp, buổi học", Noi.MAY, "Ghi và cắt đoạn 3 phút trên máy", "Không dùng"),
        Viec("chep_loi", "Chép lời bản ghi", Noi.MAY_AO, "Gửi từng phần, đứt thì gửi tiếp", "Whisper trên máy ảo, chép cuốn chiếu"),
        Viec("tom_tat", "Tóm tắt, highlight, biên bản Word", Noi.MAY_AO, "Hiện kết quả, lưu ghi chú", "AI Team tóm tắt từ lời chép"),
        Viec("hop_online", "Vào họp Zoom/Meet/Teams", Noi.MAY_AO, "Lấy đường dẫn từ lịch, người dùng bấm", "Bot họp trên máy ảo, tự rời khi ít người, im lặng 20 phút hoặc hết giờ"),
        Viec("viec_lon", "Việc có tệp, tài liệu, code", Noi.MAY_AO, "Đính kèm, theo dõi tiến độ", "Claude/Copilot qua AI Team"),
        Viec("gui_dang", "Gửi thư, nhắn tin, đăng bài", Noi.MAY_AO, "Chỉ soạn nháp", "Hộp chờ duyệt; người dùng tự duyệt mới gửi"),
    )

    fun tra(ma: String): Viec? = BANG.firstOrNull { it.ma == ma }

    private fun fold(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()

    /** Luật nhận việc theo câu lệnh (đã bỏ dấu). Thứ tự quan trọng: việc giao đi được xét trước. Chỉ bắt câu ra lệnh rõ. */
    private val LUAT: List<Pair<String, Regex>> = listOf(
        "hop_online" to Regex("(zoom\\.us/|meet\\.google\\.com/|teams\\.(microsoft|live)\\.com/|\\b(vao|tham gia|ghi|ngoi) (phong )?hop (online|truc tuyen|zoom|meet|teams)\\b|\\bvao (phong hop|hop) (giup|thay|ho)\\b)"),
        "gui_dang" to Regex("\\b(gui (thu|email|mail|tin|zalo|tin nhan)|nhan tin (cho|toi)|dang (bai|len|status)|tra loi (thu|email|mail|tin nhan))\\b"),
        "tom_tat" to Regex("\\b(tom tat (buoi|cuoc hop|ban ghi|ghi am|bai giang|bai hoc)|bien ban (hop|cuoc hop|buoi)|chep loi(?! (truc tiep|va dich))|go bang)\\b"),
        "viec_lon" to Regex("\\b(soan|lam|tao|viet|lap|sua) (giup |cho |ho )?(\\w+ )?(cong van|bao cao|ke hoach|to trinh|de cuong|de thi|de on|giao an|file|tep|word|excel|powerpoint|slide|docx|xlsx|pptx|code|trang web|ung dung)\\b|\\b(lap trinh|viet code|sua code|sua loi code)\\b"),
        "ocr" to Regex("\\b(quet chu|doc chu trong anh|nhan dang chu|ocr)\\b"),
        "doc_to" to Regex("\\b(doc to|doc cho (toi|anh|em|minh) nghe)\\b"),
        "nhac" to Regex("\\b(nhac (toi|anh|em|minh)|dat bao thuc|hen gio|bao thuc)\\b"),
        "lich" to Regex("\\b(lich (hom nay|ngay mai|tuan nay|tuan sau|cong tac|hop)|co hop gi|hop luc may gio)\\b"),
    )

    /** Mã việc của một câu lệnh; không rõ thì null (AI trên máy tự xử lý như hỏi đáp nhanh). */
    fun nhanViec(cau: String): String? {
        val f = fold(cau)
        return LUAT.firstOrNull { it.second.containsMatchIn(f) }?.first
    }

    /** Câu cần trí tuệ/kiến thức/hỏi đáp tự nhiên: AI Team làm (mạnh hơn nhiều), PAOS Brain chỉ điều phối và trình bày lại. */
    private val TRI_TUE = Regex("""\b(soan|viet (giup|cho|ho|bai|thu|loi|doan|email|mail|tin|lai)|tom tat|tom luoc|dich (sang|qua|ra|giup|cau|doan|bai)|giai thich|phan tich|phan biet|so sanh|danh gia|lap ke hoach|ke hoach|tu van|goi y|y tuong|gop y|de xuat|chinh sua|sua lai|ke ten|tim hieu|kiem tra (gmail|mail|thu|email|trang web|web|may|he thong)|la gi|nghia la|tac dung|cong dung|chu tri|bai thuoc|vi thuoc|huyet|kinh lac|benh|trieu chung|chan doan|dieu tri|phac do|lieu dung|thuoc|tai sao|vi sao|nguyen nhan|nhu the nao|lam sao|cach (viet|lam|tinh|tri|chua)|code|lap trinh|cong thuc|de thi|cau hoi on|giao an|bai giang|tieng anh|english|thuc don|kich ban|bai viet|mail gi|thu gi|co thu nao|gmail|google drive)\b""")
    private val NHO_AI_TEAM = Regex("""(giao|nho|chuyen|gui)\s+(cho\s+|sang\s+|len\s+)?(ai team|may ao|may chu)|ai team (lam|xu ly)""")
    private val CO_TEP = Regex("""\b(excel|word|docx|xlsx|pptx|powerpoint|slide|file|tep|bang tinh)\b""")

    /**
     * Việc phải giao máy ảo NGAY (không thử trên máy), hoặc null = AI trên máy làm trước.
     * Giao ngay: người dùng nhờ rõ AI Team; vào họp, gửi/đăng, chép lời (máy không làm được);
     * tóm tắt khi không kèm đoạn văn (buổi học/cuộc họp nằm trên máy ảo); việc lớn cần tạo tệp.
     * Còn lại (tóm tắt đoạn văn có sẵn, soạn thảo ngắn) AI trên máy làm trước; chưa đạt thì người dùng bấm nhờ AI Team.
     */
    fun giaoNgay(cau: String): Viec? {
        val f = fold(cau)
        val ma = nhanViec(cau)
        if (NHO_AI_TEAM.containsMatchIn(f)) return tra(ma ?: "viec_lon")
        val v = ma?.let { tra(it) } ?: return null
        if (v.noi != Noi.MAY_AO) return null
        return when (ma) {
            // Tóm tắt đoạn văn có sẵn: không phải "việc máy ảo bắt buộc"; canTriTue sẽ giao AI Team khi có, không có thì máy làm tạm.
            "tom_tat" -> if (cau.indexOfAny(charArrayOf(':', '\n')) in 1..100 || cau.length > 160) null else v
            "viec_lon" -> if (CO_TEP.containsMatchIn(f)) v else null
            else -> v
        }
    }

    /**
     * Câu cần trí tuệ (soạn, tóm tắt, giải thích, dịch, kiến thức chuyên môn…) → giao AI Team khi có. Không tính lệnh thao tác
     * trên máy (luật cứng) và câu hỏi cách dùng PAOS (bản đồ tính năng): hai loại đó PAOS Brain tự làm.
     */
    fun canTriTue(cau: String): Boolean {
        if (com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen.phanTich(cau) != null) return false
        if (com.drtamphuc.aiteam.os.brain.BanDoTinhNang.traLoi(cau) != null) return false
        return TRI_TUE.containsMatchIn(fold(cau))
    }

    /**
     * Khi AI Team đang nối: mọi câu trò chuyện, hỏi han đều để ChatGPT, Claude, Antigravity, DeepSeek trả lời.
     * Trước đây chỉ câu trúng từ khoá mới được giao, còn lại rơi về AI nhỏ trên máy nên câu trả lời kém.
     * Máy chỉ giữ thao tác trên máy, cách dùng PAOS, lời chào và câu quá ngắn.
     */
    fun nenGiao(cau: String): Boolean {
        if (canTriTue(cau)) return true
        if (cau.trim().split(Regex("\\s+")).size < 3) return false
        return com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen.phanTich(cau) == null &&
            com.drtamphuc.aiteam.os.brain.BanDoTinhNang.traLoi(cau) == null &&
            !com.drtamphuc.aiteam.os.brain.TroLyBrain.laLenhRaRa(cau) &&
            com.drtamphuc.aiteam.os.brain.ChaoHoi.dap(cau, "bạn", true) == null
    }

    /** Lời dặn đưa vào AI trên máy: biết việc nào của mình, việc nào giao máy ảo. */
    fun loiDanAi(): String = buildString {
        append("Phân việc: bạn tự làm trên máy: ")
        append(BANG.filter { it.noi != Noi.MAY_AO }.joinToString("; ") { it.ten.lowercase() })
        append(". Việc do AI Team làm (AI Team mạnh hơn bạn; bạn chỉ điều phối, không tự làm khi có AI Team): ")
        append(BANG.filter { it.noi == Noi.MAY_AO }.joinToString("; ") { it.ten.lowercase() })
        append(". Khi buộc phải làm tạm (mất mạng, AI Team bận), nói rõ là làm tạm và đề nghị nhờ AI Team kiểm tra.")
    }

    /**
     * Quyết định nơi xử lý một lượt. [localDat]: AI trên máy tự chấm kết quả dùng được; [nguoiYeuCau]: người dùng bấm
     * nhờ máy chủ; [daGhep]: máy đã nối máy chủ. Chưa nối máy chủ thì luôn ở trên máy (việc MAY_AO chờ có mạng).
     */
    fun quyet(ma: String, localDat: Boolean, nguoiYeuCau: Boolean = false, daGhep: Boolean = true): Noi {
        val v = tra(ma) ?: return if (daGhep) Noi.MAY_AO else Noi.MAY
        return when (v.noi) {
            Noi.MAY -> Noi.MAY
            Noi.MAY_AO -> Noi.MAY_AO
            Noi.MAY_TRUOC -> if (daGhep && (nguoiYeuCau || !localDat)) Noi.MAY_AO else Noi.MAY
        }
    }
}
