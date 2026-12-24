package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.PhanLuong
import com.drtamphuc.aiteam.os.ai.PhanLuong.Noi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhanLuongTest {
    @Test fun bangDuVaKhongTrungMa() {
        assertEquals(PhanLuong.BANG.size, PhanLuong.BANG.map { it.ma }.toSet().size)
        assertTrue(PhanLuong.BANG.count { it.noi == Noi.MAY } >= 6)
    }

    @Test fun localTruocMayAoKhiChuaDat() {
        assertEquals(Noi.MAY, PhanLuong.quyet("ocr", localDat = true))
        assertEquals(Noi.MAY_AO, PhanLuong.quyet("ocr", localDat = false))
        assertEquals(Noi.MAY_AO, PhanLuong.quyet("tri_tue", localDat = true))
        assertEquals(Noi.MAY, PhanLuong.quyet("hoi_nhanh", localDat = false, nguoiYeuCau = true))
    }

    @Test fun viecRiengTuLuonTrenMay() {
        listOf("lich", "goi_y_viec", "nhac", "ghi_am").forEach { assertEquals(it, Noi.MAY, PhanLuong.quyet(it, localDat = false, nguoiYeuCau = true)) }
        assertEquals(Noi.MAY_AO, PhanLuong.quyet("chep_loi", localDat = true))
    }

    @Test fun aiTrenMayNhanRaViecCuaMinhVaViecGiaoDi() {
        val giao = mapOf(
            "Vào họp Zoom giúp anh https://zoom.us/j/123456" to "hop_online",
            "tóm tắt buổi học sáng nay" to "tom_tat",
            "soạn công văn mời họp giao ban" to "viec_lon",
            "gửi email cho phòng đào tạo" to "gui_dang",
            "làm giúp file excel chấm công" to "viec_lon",
        )
        giao.forEach { (cau, ma) ->
            assertEquals(cau, ma, PhanLuong.nhanViec(cau))
            assertEquals(cau, Noi.MAY_AO, PhanLuong.tra(ma)!!.noi)
        }
        assertEquals("nhac", PhanLuong.nhanViec("nhắc anh 3 giờ chiều họp khoa"))
        assertEquals("lich", PhanLuong.nhanViec("lịch hôm nay có gì"))
        assertEquals("doc_to", PhanLuong.nhanViec("đọc to đoạn này"))
        // Câu hỏi thường không bị giao đi.
        listOf("hoàng kỳ có tác dụng gì", "mấy giờ rồi", "cuộc họp là gì", "báo cáo là gì").forEach { assertEquals(it, null, PhanLuong.nhanViec(it)) }
    }

    @Test fun loiDanAiNeuRoViecGiaoDi() {
        val d = PhanLuong.loiDanAi()
        assertTrue(d.contains("AI Team"))
        assertTrue(d.contains("làm tạm"))
        assertTrue(d.contains("chép lời bản ghi"))
        assertTrue(d.contains("quét chữ"))
    }

    @Test fun mayLamTruocChiGiaoNgayViecMayKhongLamDuoc() {
        fun g(c: String) = PhanLuong.giaoNgay(c)?.ma
        // Tóm tắt đoạn văn có sẵn: máy làm trước, không tự ghi chú, không giao đi.
        assertEquals(null, g("tóm tắt: Thứ hai họp giao ban lúc 7 giờ. Cần mang báo cáo tuần."))
        assertEquals(null, g("tom tat giup anh\nNgày mai nghỉ học, bù vào thứ bảy."))
        assertEquals(null, g("soạn công văn mời họp giao ban"))
        assertEquals(null, g("hoàng kỳ có tác dụng gì"))
        // Máy không làm được: giao ngay.
        assertEquals("tom_tat", g("tóm tắt buổi học sáng nay"))
        assertEquals("hop_online", g("Vào họp Zoom giúp anh https://zoom.us/j/123456"))
        assertEquals("gui_dang", g("gửi email cho phòng đào tạo"))
        assertEquals("viec_lon", g("làm giúp file excel chấm công"))
        // Người dùng nhờ rõ AI Team.
        assertEquals("viec_lon", g("nhờ AI Team soạn công văn mời họp"))
    }

    /** Sếp chốt 20/12: AI Team là cốt lõi; PAOS Brain điều phối, việc cần trí tuệ giao AI Team, chỉ làm tạm khi không có AI Team. */
    @Test fun viecCanTriTueGiaoAiTeamThaoTacMayGiuLai() {
        listOf("soạn tin nhắn xin nghỉ họp chiều nay", "tóm tắt: Sáng nay họp giao ban, nộp báo cáo trước thứ sáu.",
            "hoàng kỳ có tác dụng gì", "huyết hợp cốc ở đâu", "dịch sang tiếng Anh: chúc anh một ngày tốt lành",
            "giải thích ngắn bát cương là gì", "viết giúp lời chúc mừng năm mới", "lập kế hoạch ôn thi tuần này",
            "viết code đọc file excel").forEach { assertTrue(it, PhanLuong.canTriTue(it)) }
        listOf("27*15 bằng bao nhiêu", "bây giờ là mấy giờ", "xem việc hôm nay", "tìm ghi chú giấy A4", "hôm nay có lịch gì",
            "bật riêng tư thế nào", "chế độ tối ở đâu", "ghi chú: mua giấy A4", "chào em", "bạn là ai").forEach { assertFalse(it, PhanLuong.canTriTue(it)) }
    }
}
