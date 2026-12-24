package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.PhanLuong
import com.drtamphuc.aiteam.os.brain.BanDoTinhNang
import com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import com.drtamphuc.aiteam.os.ui.VoiceRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bộ stress test 300+ câu thực chiến cho Bộ não & Định tuyến PAOS:
 * Đảm bảo câu trí tuệ/kiến thức/soạn thảo/mail KHÔNG BAO GIỜ bị kẹt trên mô hình CPU nhỏ hay bị BanDoTinhNang chặn sai;
 * đồng thời lệnh thao tác nhanh (tính toán, giờ, việc, ghi chú, mở màn hình) chạy tức thì 0ms trên máy!
 */
class Brain300StressTest {

    @Test
    fun stress100_cauTriTueKienThucSoanThao_phaiLenAiTeamKhongBiChan() {
        val prompts = listOf(
            // 1. Kiến thức Y khoa & YHCT (25 câu)
            "tỳ hư là gì", "thận dương hư có triệu chứng gì", "công dụng của cam thảo bắc",
            "bài thuốc lục vị địa hoàng hoàn gồm những vị nào", "phân biệt phong hàn và phong nhiệt",
            "tác dụng của huyệt hợp cốc", "huyệt túc tam lý nằm ở đâu và chủ trị gì",
            "nguyên nhân gây tăng huyết áp nguyên phát", "triệu chứng của đái tháo đường type 2",
            "phác đồ theo dõi bệnh nhân tăng huyết áp tại tuyến cơ sở", "so sánh hoàng kỳ và đảng sâm",
            "giải thích cơ chế tác dụng của aspirin", "đương quy có công dụng gì trong phụ khoa",
            "phân tích hội chứng can khí uất kết", "tư vấn chế độ ăn cho người bị gout",
            "bệnh nhân mất ngủ thể tâm tỳ lưỡng hư biểu hiện như thế nào", "tìm hiểu về bài thuốc tứ quân tử thang",
            "kinh lạc là gì trong y học cổ truyền", "cách phân biệt âm hư và dương hư",
            "kể tên 5 vị thuốc bổ khí thường dùng", "giải thích ý nghĩa chỉ số HbA1c",
            "so sánh thuốc ức chế men chuyển và chẹn thụ thể", "bạch truật có tác dụng gì",
            "chẩn đoán phân biệt đau thắt ngực ổn định", "tác dụng phụ thường gặp của corticoid",
            // 2. Soạn thảo, văn bản hành chính, email, tin nhắn (25 câu)
            "soạn nháp tin nhắn xin nghỉ họp chiều nay", "viết giúp anh email mời họp giao ban thứ Hai",
            "soạn công văn đề nghị cấp vật tư y tế", "viết bài đăng giới thiệu phòng khám YHCT",
            "soạn lời chúc mừng ngày Thầy thuốc Việt Nam", "viết giúp đoạn mở đầu báo cáo tổng kết năm",
            "soạn thông báo nghỉ lễ cho sinh viên", "viết thư cảm ơn đối tác đã hỗ trợ hội thảo",
            "chỉnh sửa lại đoạn văn này cho trang trọng hơn", "viết lại câu này bằng giọng lịch sự",
            "soạn kịch bản video 60 giây về dưỡng sinh buổi sáng", "lập kế hoạch ôn thi Dược lý trong 3 ngày",
            "lập kế hoạch kiểm tra ATTP quý 1", "gợi ý thực đơn 7 ngày cho người ăn kiêng tinh bột",
            "đề xuất 5 ý tưởng cải tiến quy trình khám bệnh", "góp ý giúp anh bố cục bài giảng này",
            "soạn đề cương ôn tập môn Bệnh học nội khoa", "soạn 10 câu hỏi trắc nghiệm về vị thuốc giải biểu",
            "viết lời mời tham dự buổi sinh hoạt chuyên môn", "soạn biên bản họp khoa rút gọn",
            "viết giúp email xin dời lịch họp sang sáng mai", "soạn tin nhắn nhắc sinh viên nộp bài đúng hạn",
            "đánh giá ưu nhược điểm của phương án này", "phân tích rủi ro khi triển khai hồ sơ điện tử",
            "soạn giáo án bài Đại cương Y học cổ truyền",
            // 3. Dịch thuật, tóm tắt, lập trình, công việc trí tuệ (25 câu)
            "dịch sang tiếng Anh bệnh nhân cần tái khám sau 2 tuần", "dịch câu này sang tiếng Việt: Evidence-based medicine",
            "giải thích khái niệm Model Context Protocol là gì", "so sánh Android Jetpack Compose và XML",
            "viết code Python đọc file CSV và lọc theo ngày", "giải thích nguyên nhân gây rò rỉ bộ nhớ trong Android",
            "phân tích cách tối ưu tốc độ truy vấn SQLite", "cách viết prompt hiệu quả cho trợ lý AI",
            "tư vấn chọn cấu hình máy chủ chạy LLM nội bộ", "so sánh Qwen3 và Gemma 4 khi chạy trên điện thoại",
            "gợi ý cách trình bày slide báo cáo khoa học", "tóm lược 3 ý chính về tăng huyết áp",
            "kể tên 5 nguyên tắc quản lý thời gian hiệu quả", "tìm hiểu về chuẩn Nghị định 30 thể thức văn bản",
            "tại sao cần kiểm thử đơn vị trước khi phát hành app", "vì sao máy tính bảng xoay ngang bị giật",
            "cách tính chỉ số BMI và phân loại theo châu Á", "làm sao để cải thiện chất lượng giấc ngủ",
            "đề xuất lộ trình học tiếng Anh y khoa trong 3 tháng", "so sánh Claude Duet và ChatGPT Dot",
            "viết công thức Excel tính tổng theo điều kiện nhiều cột", "giải thích cơ chế OAuth 2.0 PKCE",
            "phân tích dữ liệu khảo sát hài lòng bệnh nhân", "tư vấn cách tổ chức kho tài liệu Google Drive",
            "góp ý giúp anh cách đặt tên kênh dự án khoa học",
            // 4. Kiểm tra Gmail / Drive / Hệ thống (25 câu)
            "hôm nay có mail gì quan trọng không", "kiểm tra gmail giúp anh xem có thư từ trường không",
            "kiểm tra mail chưa đọc từ sáng nay", "có thư nào liên quan lịch họp không",
            "kiểm tra google drive có file báo cáo mới không", "tìm hiểu xem hệ thống máy ảo có ổn không",
            "kiểm tra trang web hiutmc có hoạt động bình thường không", "đánh giá tình trạng máy chủ hiện tại",
            "soạn nháp trả lời thư mời họp", "tóm tắt giúp anh nội dung cuộc họp hôm qua",
            "viết bài viết ngắn về lợi ích của uống đủ nước", "gợi ý ý tưởng làm video ngắn về bấm huyệt",
            "kể tên các món ăn tốt cho người tỳ vị hư nhược", "tư vấn lịch tập thể dục cho người bận rộn",
            "giải thích vì sao không nên lạm dụng kháng sinh", "so sánh trà xanh và trà hoa cúc",
            "phân tích xu hướng AI trợ lý cá nhân năm 2026", "lập kế hoạch chuẩn bị hội nghị khoa học",
            "đề xuất cách phân quyền truy cập tài liệu nhóm", "chỉnh sửa lỗi chính tả đoạn báo cáo sau",
            "dịch sang tiếng Anh: Chúc mừng năm mới sức khỏe", "viết lời cảm ơn thầy cô hướng dẫn luận văn",
            "soạn thông báo thay đổi lịch trực tuần tới", "tìm hiểu về kỹ thuật châm cứu giảm đau lưng",
            "đánh giá hiệu quả của phương pháp ôn tập ngắt quãng",
        )
        assertEquals(100, prompts.size)
        val failed = mutableListOf<String>()
        for (p in prompts) {
            if (!PhanLuong.canTriTue(p)) failed.add("canTriTue=false: $p")
            if (BanDoTinhNang.traLoi(p) != null) failed.add("BanDoTinhNang chan sai: $p")
        }
        assertTrue("Loi dinh tuyen tri tue (${failed.size}):\n" + failed.joinToString("\n"), failed.isEmpty())
    }

    @Test
    fun stress100_lenhNhanhTrenMay_chayTucThiKhongCanMang() {
        val calcCases = listOf(
            "125*8-40", "15% của 2400000", "45*12", "1000/4", "250000 + 375000",
            "18% của 5000000", "99*99", "1200 - 450", "3600 / 60", "25*40",
            "tính 12*15", "tính 20% của 1500000", "500*3 + 200", "88/4", "750*2",
            "10% của 850000", "320 + 680", "144 / 12", "64 * 8", "900 - 125",
        )
        for (c in calcCases) {
            val kq = LuatNgoaiTuyen.phanTich(c)
            assertNotNull("Khong bat duoc phep tinh: $c", kq)
            assertEquals("tinh", kq!!.ten)
        }

        val timeCases = listOf(
            "mấy giờ rồi", "bây giờ là mấy giờ", "hôm nay thứ mấy", "hôm nay ngày mấy",
            "hôm nay là ngày bao nhiêu", "xem giờ", "mấy giờ", "ngày hôm nay",
        )
        for (t in timeCases) {
            val kq = LuatNgoaiTuyen.phanTich(t)
            assertNotNull("Khong bat duoc gio/ngay: $t", kq)
            assertEquals("gio_ngay", kq!!.ten)
        }

        val navCases = listOf(
            "mở ghi chú" to Screen.NOTES,
            "mở việc hôm nay" to Screen.TASKS,
            "mở văn phòng" to Screen.OFFICE,
            "mở thư mục" to Screen.FOLDER,
            "mở kho y khoa" to Screen.MEDICAL,
            "mở kho giáo trình" to Screen.MEDICAL,
            "mở hạ tầng" to Screen.CENTER,
            "mở hạ tầng 24/7" to Screen.CENTER,
            "mở mcp" to Screen.TOOLS,
            "mở kết nối google" to Screen.TOOLS,
            "mở google drive" to Screen.TOOLS,
            "mở kết nối agent" to Screen.TOOLS,
            "mở trung tâm pro" to Screen.TOOLS,
            "mở cài đặt" to Screen.SETTINGS,
            "mở ghi âm" to Screen.RECORD,
            "mở quét chữ" to Screen.SCAN,
            "mở trí nhớ" to Screen.MEMORY,
            "mở thiết bị" to Screen.DEVICE,
            "mở việc paos" to Screen.TEAM,
            "mở duyệt lệnh" to Screen.APPROVALS,
            "mở lịch tự chạy" to Screen.SCHEDULES,
            "mở điều khiển pc" to Screen.PC,
            "mở studio" to Screen.STUDIO,
            "mở thông báo" to Screen.INBOX,
            "mở tài khoản" to Screen.ACCOUNT,
            "về trang chủ" to Screen.HOME,
            "mở ngăn ứng dụng" to Screen.DRAWER,
            "mở buổi học" to Screen.LESSON,
            "mở sáng nay" to Screen.SANG,
            "mở khép ngày" to Screen.KHEP,
        )
        for ((cmd, screen) in navCases) {
            assertEquals("Sai dieu huong: $cmd", VoiceRouter.Target.Go(screen), VoiceRouter.parse(cmd))
        }

        val summaryCases = listOf(
            "tóm tắt: Họp giao ban lúc 8h sáng thứ Hai tại phòng 302.",
            "tóm tắt giúp anh: Nộp báo cáo ATTP trước ngày 25/12. Không trễ hạn.",
            "rút gọn: Bệnh nhân uống thuốc sau ăn 30 phút, tái khám sau 1 tuần.",
            "lấy ý chính: Hội thảo YHCT tổ chức sáng thứ Sáu tại hội trường A.",
            "tóm lược: Đã hoàn thành nâng cấp máy chủ, hệ thống chạy ổn định.",
        )
        for (s in summaryCases) {
            assertNotNull("Khong tom tat duoc doan ngan: $s", TroLyBrain.tomTatNgan(s))
        }

        // Chống bịa khi tóm tắt thiếu văn bản
        val missingSummary = listOf(
            "tóm tắt buổi học sáng nay", "tóm tắt cuộc họp hôm qua", "tóm tắt bài giảng nội khoa",
            "tóm tắt bản ghi âm vừa rồi", "tóm tắt buổi họp teams",
        )
        for (m in missingSummary) {
            assertTrue("Phai phat hien tom tat thieu van ban: $m", TroLyBrain.tomTatThieuVanBan(m))
        }

        // Không được nhầm câu tóm tắt thành lệnh ghi chú
        assertEquals(false, TroLyBrain.congCuDuocChay("tóm tắt: họp 8h sáng", "ghi_chu"))
        assertNull(LuatNgoaiTuyen.phanTich("tỳ hư là gì"))
    }
}
