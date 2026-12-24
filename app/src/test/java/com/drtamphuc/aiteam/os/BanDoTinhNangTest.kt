package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.BanDoTinhNang
import com.drtamphuc.aiteam.os.brain.HuongDan
import com.drtamphuc.aiteam.os.ui.VoiceRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Đo độ phủ: PAOS Brain mở, chỉ cách dùng, giải thích và điều khiển được bao nhiêu phần trăm tính năng. */
class BanDoTinhNangTest {
    private fun id(q: String) = BanDoTinhNang.traLoi(q)?.id

    /** Câu người dùng hay nói thật, kèm tính năng đúng. */
    private val CAU_THAT = listOf(
        "làm sao để ghi âm cuộc họp" to "ghi-am", "ghi âm ở đâu" to "ghi-am", "cách quét chữ từ ảnh" to "quet-chu",
        "chụp tài liệu lấy chữ thế nào" to "quet-chu", "muốn đổi màu giao diện" to "mau-sac", "chữ nhỏ quá, làm sao cho to" to "co-chu",
        "bật chế độ tối" to "sang-toi", "chuyển sang tối" to "sang-toi", "chữ to hơn" to "co-chu", "chữ rất lớn" to "co-chu",
        "đổi màu giấy ấm" to "mau-sac", "bật riêng tư" to "rieng-tu", "tắt riêng tư" to "rieng-tu",
        "làm sao nối chatgpt" to "noi-ai", "khóa api để làm gì" to "noi-ai", "cách tạo tài khoản" to "tai-khoan",
        "đăng xuất thế nào" to "dang-xuat", "xóa tài khoản ở đâu" to "dang-xuat", "làm sao có kho tri thức y khoa" to "kho-y-khoa-paos",
        "kho tri thức là gì" to "kho-y-khoa-paos", "nạp file paos thế nào" to "nap-paos", "cách nạp tài liệu cho AI" to "tri-thuc",
        "cài qwen3 thế nào" to "qwen-gemma", "gemma 4 là gì" to "qwen-gemma", "paos brain là gì" to "paos-brain",
        "cập nhật bộ não ở đâu" to "paos-brain", "không có wifi tải được không" to "du-lieu-di-dong",
        "làm sao xem lịch google" to "doc-lich", "lịch hôm nay xem ở đâu" to "doc-lich", "thêm sự kiện vào lịch thế nào" to "them-su-kien",
        "mở gmail" to "gmail", "đọc thư ở đâu" to "gmail", "google drive mở ở đâu" to "drive",
        "làm sao đặt paos làm màn hình chính" to "launcher", "sắp xếp trang chủ thế nào" to "sap-xep", "thêm widget" to "widget",
        "đổi biểu tượng ứng dụng" to "bieu-tuong", "đổi mặt robot" to "mat-robot", "robot nổi trên màn hình tắt sao" to "bong-robot",
        "đổi tên paos gọi tôi" to "ten-goi", "xem lại giới thiệu" to "gioi-thieu", "kiểm tra bản mới" to "cap-nhat-app",
        "không nhận được thông báo" to "thong-bao-paos", "app bị tắt ngầm" to "chay-nen", "điều khoản ở đâu" to "dieu-khoan",
        "cử chỉ vuốt để quay lại" to "cu-chi", "mở word" to "van-phong", "mở file excel thế nào" to "van-phong",
        "quản lý tệp ở đâu" to "thu-muc", "tìm ghi chú cũ" to "tim-ghi-chu", "lấy lại ghi chú đã xoá" to "xoa-ghi-chu",
        "đánh dấu xong việc thế nào" to "xong-viec", "danh sách việc ở đâu" to "viec", "tóm tắt cuộc họp thế nào" to "tom-tat",
        "buổi học dùng thế nào" to "buoi-hoc", "trí nhớ là gì" to "tri-nho", "tìm ứng dụng trên máy" to "ngan-ung-dung",
        "cuộc mới ở đâu" to "cuoc-moi", "nói với paos thế nào" to "noi", "đọc to câu trả lời" to "doc-to",
        "sao chép câu trả lời" to "sao-chep", "tra mạng là gì" to "tra-mang", "cách tính phần trăm" to "tinh",
        "studio làm video được không" to "studio", "điều khiển máy tính thế nào" to "dieu-khien-pc", "lịch tự chạy là gì" to "lich-tu-chay",
        "công cụ ai ở đâu" to "cong-cu", "mcp là gì" to "cong-cu", "thiết bị và ai" to "thiet-bi", "cài đặt" to "cai-dat",
    )

    /** Câu không phải về PAOS: không được nuốt (để tri thức, máy tính, ghi chú xử lý). */
    private val KHONG_PHAI = listOf(
        "cúc hoa là gì", "Cúc hoa là gì?", "tác dụng của bạch truật", "cách dùng thuốc hạ sốt cho trẻ", "huyết áp cao nên ăn gì",
        "tính 2+3", "ghi chú mai 8 giờ họp", "thêm việc nộp báo cáo mai", "lịch sử y học cổ truyền", "bệnh tiểu đường là gì",
        "châm cứu huyệt hợp cốc thế nào", "mấy giờ rồi", "xin chào", "cảm ơn", "kinh lạc là gì", "ngũ hành là gì",
    )

    @Test fun doPhu() {
        var dat = 0; var tong = 0
        val truot = mutableListOf<String>()
        fun thu(q: String, dung: String, kiemLoi: (BanDoTinhNang.Dap) -> Boolean = { true }) {
            tong++
            val d = BanDoTinhNang.traLoi(q)
            if (d != null && d.id == dung && kiemLoi(d)) dat++ else truot += "$q → ${d?.id}"
        }
        for (f in BanDoTinhNang.DS) {
            val ten = f.ten.lowercase()
            if (f.chiMay) { thu("mở $ten", f.id) { it.loi.contains("máy chủ riêng") }; thu("$ten là gì", f.id) { it.loi.contains("máy chủ riêng") }; continue }
            thu("làm sao dùng $ten", f.id) { it.den == f.man }       // hướng dẫn
            thu("$ten ở đâu", f.id) { it.den == f.man }              // điều hướng
            thu("$ten là gì", f.id)                                   // giải thích, tư vấn
            for ((cum, ma) in f.lam) thu(cum, f.id) { it.lam == ma }  // điều khiển
        }
        for ((q, dung) in CAU_THAT) thu(q, dung)
        val phu = dat.toDouble() / tong
        // Đối chiếu: trước bản đồ, chỉ VoiceRouter (mở màn) và HuongDan (vài câu hỏi người mới) xử lý.
        val cu = CAU_THAT.count { (q, _) -> VoiceRouter.parse(q) != null || HuongDan.phanTich(q) != null }
        println("ĐỘ PHỦ bản đồ tính năng: $dat/$tong = ${"%.1f".format(phu * 100)}% · câu thật trước đây xử lý được $cu/${CAU_THAT.size}")
        truot.forEach { println("  trượt: $it") }
        assertTrue("Độ phủ ${"%.1f".format(phu * 100)}%: ${truot.take(15)}", phu >= 0.95)
    }

    @Test fun khongNuotCauKhac() {
        for (q in KHONG_PHAI) assertNull(q, id(q))
    }

    @Test fun lenhDieuKhien() {
        assertEquals("mode_toi", BanDoTinhNang.traLoi("bật chế độ tối")?.lam)
        assertEquals("size_lon", BanDoTinhNang.traLoi("chữ to hơn")?.lam)
        assertEquals("skin_giay", BanDoTinhNang.traLoi("đổi màu giấy ấm")?.lam)
        assertEquals(null, BanDoTinhNang.traLoi("bật riêng tư")?.lam)
        assertEquals("rieng-tu", BanDoTinhNang.traLoi("chế độ riêng tư")?.id)
        // Nhiều cách nói, có dấu câu, có lời đệm.
        for (q in listOf("Bật chế độ tối", "bật chế độ tối đi", "Bật chế độ tối giúp tôi.", "chuyển sang giao diện tối", "nền đen", "bật dark mode", "chế độ ban đêm", "tôi muốn bật chế độ tối", "tắt chế độ sáng"))
            assertEquals(q, "mode_toi", BanDoTinhNang.traLoi(q)?.lam)
        for (q in listOf("tắt chế độ tối", "bật chế độ sáng", "giao diện sáng"))
            assertEquals(q, "mode_sang", BanDoTinhNang.traLoi(q)?.lam)
        assertEquals("skin_ai-trend", BanDoTinhNang.traLoi("đổi màu tím")?.lam)
        assertEquals("skin_tuoi-tre", BanDoTinhNang.traLoi("đổi sang giao diện tươi trẻ")?.lam)
        // Hỏi cách làm thì chỉ hướng dẫn, không tự đổi.
        assertEquals(null, BanDoTinhNang.traLoi("chế độ tối ở đâu")?.lam)
        // Mã lệnh nào cũng phải khớp một lựa chọn có thật trong app.
        val co = com.drtamphuc.aiteam.os.ui.Skin.entries.map { "skin_" + it.id } + com.drtamphuc.aiteam.os.ui.Mode.entries.map { "mode_" + it.id } +
            com.drtamphuc.aiteam.os.ui.TextSize.entries.map { "size_" + it.id } + "mo_sua-anh" + "mo_nghe" + "mo_dich-anh"
        for (f in BanDoTinhNang.DS) for ((cum, ma) in f.lam) assertTrue("$cum → $ma", ma in co)
    }

    @Test fun moTomTatMoManGhiAm() {
        assertEquals("tom-tat", BanDoTinhNang.traLoi("mở tóm tắt ghi âm")?.id)
        // Việc tóm tắt thật vẫn giao đi, không bị bản đồ nuốt.
        assertEquals(null, BanDoTinhNang.traLoi("tóm tắt buổi học sáng nay"))
    }

    @Test fun mayTinhONhaVaTraKho() {
        assertNull(BanDoTinhNang.traLoi("máy tính đang thế nào"))
        assertNull(BanDoTinhNang.traLoi("tra kho tri thức cam thảo"))
        assertEquals("kho-y-khoa-paos", BanDoTinhNang.traLoi("mở kho tri thức")?.id)
        assertEquals("tinh", BanDoTinhNang.traLoi("máy tính bỏ túi ở đâu")?.id)
    }

    @Test fun huyViecKhongMoTaiKhoan() {
        assertNull(BanDoTinhNang.traLoi("huy viec"))
        assertNull(BanDoTinhNang.traLoi("hủy việc đang chạy"))
        assertEquals("dang-xuat", BanDoTinhNang.traLoi("hủy tài khoản ở đâu")?.id)
    }

    // Ca thật 21/12 (quét "mở X" bản 157).
    @Test fun moXemGioTraLoiNgayTrenMay() {
        val d = BanDoTinhNang.traLoi("mo xem gio")
        assertEquals("gio", d?.id)
        assertTrue(d!!.loi, d.loi.startsWith("Bây giờ là "))
    }
    @Test fun moTinhToanKhongDayLenAiTeam() = assertEquals("tinh", BanDoTinhNang.traLoi("mo tinh toan")?.id)
    @Test fun moPaosBrainMoManThietBi() = assertEquals("paos-brain", BanDoTinhNang.traLoi("mo paos brain")?.id)
    @Test fun vanPhongThuMucVaoThangManRiengKhiCoAiTeam() {
        val vp = BanDoTinhNang.traLoi("mo van phong")!!
        val tm = BanDoTinhNang.traLoi("mo thu muc")!!
        assertEquals(com.drtamphuc.aiteam.os.Screen.OFFICE, BanDoTinhNang.manThat(vp, chuan = false))
        assertEquals(com.drtamphuc.aiteam.os.Screen.FOLDER, BanDoTinhNang.manThat(tm, chuan = false))
        assertEquals(vp.den, BanDoTinhNang.manThat(vp, chuan = true))
    }
    @Test fun moManMayChuBangChuGoKhongLenAiTeam() {
        mapOf("mở việc paos" to com.drtamphuc.aiteam.os.Screen.TEAM, "mở duyệt lệnh" to com.drtamphuc.aiteam.os.Screen.APPROVALS, "mở lịch tự chạy" to com.drtamphuc.aiteam.os.Screen.SCHEDULES,
            "mở studio" to com.drtamphuc.aiteam.os.Screen.STUDIO, "mở điều khiển pc" to com.drtamphuc.aiteam.os.Screen.PC).forEach { (c, m) ->
            assertEquals(c, VoiceRouter.Target.Go(m), VoiceRouter.parse(c))
        }
    }

    /** Ca thật 23/12 trên OPPO: gõ "chep loi truc tiep" bị bảo phải nối AI bên ngoài. */
    @Test fun chepLoiVaDichAnhMoThang() {
        listOf("chep loi truc tiep", "mở chép lời trực tiếp", "bật phụ đề nổi").forEach { assertEquals(it, "mo_nghe", BanDoTinhNang.traLoi(it)?.lam) }
        assertEquals("mo_dich-anh", BanDoTinhNang.traLoi("dịch ảnh giúp em")?.lam)
        assertEquals(null, BanDoTinhNang.traLoi("chép lời trực tiếp dùng thế nào")?.lam)
        listOf("dịch anh văn giúp em", "dich anh van", "dịch anh sang việt", "sửa anh đoạn này").forEach { assertEquals(it, null, BanDoTinhNang.traLoi(it)?.lam) }
        assertEquals("mo_dich-anh", BanDoTinhNang.traLoi("dich anh")?.lam)
        assertEquals(null, com.drtamphuc.aiteam.os.ai.PhanLuong.nhanViec("chép lời trực tiếp"))
        assertEquals("tom_tat", com.drtamphuc.aiteam.os.ai.PhanLuong.nhanViec("chép lời buổi học sáng nay"))
    }
}
