package com.drtamphuc.aiteam.os.brain

import org.junit.Assert.*
import org.junit.Test

class BuocTiepTest {
    private val dap = "Tỳ hư là tình trạng công năng vận hoá của Tỳ suy giảm, ăn kém, mệt mỏi."
    private fun nhan(q: String, d: String = dap, t: List<String> = emptyList()) = BuocTiep.goiY(q, d, t).map { it.nhan }
    @Test fun dungBuocTheoViec() {
        assertEquals("Nhắc tôi theo kế hoạch", nhan("lập kế hoạch ôn thi Nội cơ sở 3 ngày", t = listOf("ketqua/a.docx")).first())
        assertEquals("Đố tôi 3 câu", nhan("tỳ hư là gì").last())
        assertEquals("Hỏi tôi từng câu", nhan("tao 5 cau trac nghiem ve ty hu").first())
        assertEquals(listOf("Tóm 5 ý chính"), nhan("làm báo cáo tháng", t = listOf("ketqua/b.docx")))
    }
    @Test fun khongChenKhiKhongHopLe() {
        assertTrue(nhan("tôi bị đau ngực là gì").isEmpty()); assertTrue(nhan("kê đơn thuốc hạ sốt cho tôi").isEmpty())
        assertTrue("đang đố từng câu thì không chen", nhan("Đố tôi 3 câu ngắn về phần vừa rồi, hỏi từng câu một.").isEmpty())
        assertTrue(nhan("tỳ hư là gì", "⚠ Lỗi mạng, thử lại nhé, máy chủ chưa trả lời kịp thời").isEmpty()); assertTrue(nhan("mở zalo").isEmpty())
    }
    @Test fun hoiNhanhMoiCauKeTiep() {
        val nay = java.time.LocalDate.of(2026, 12, 24)
        val b = BuocTiep.hoiNhanh("hôm nay tôi có lịch gì", "Hôm nay bạn không có lịch hay việc nào tới hạn.", nay)
        assertEquals("Ngày mai có gì?", b.first().nhan); assertTrue(b.all { it.ngay })
        assertEquals("câu gợi ý phải tự trả lời được trên máy", nay.plusDays(1), HoiNhanh.ngayHoi(b.first().lenh, nay))
        assertEquals(com.drtamphuc.aiteam.os.ngay.DieuNhac.Kieu.XEM, com.drtamphuc.aiteam.os.ngay.DieuNhac.hieu(b.last().lenh).let { (it as com.drtamphuc.aiteam.os.ngay.DieuNhac.Doi).kieu })
        assertEquals(1, BuocTiep.hoiNhanh("thời tiết hôm nay", "Đà Lạt 20 độ", nay).size); assertTrue(BuocTiep.hoiNhanh("thời tiết ngày mai", "Đà Lạt 20 độ", nay).isEmpty())
    }
    @Test fun trenMayKhongMoiViecKhongLamDuoc() {
        assertEquals("Dễ hiểu hơn", BuocTiep.trenMay("tỳ hư là gì", dap).first().nhan)
        assertFalse(BuocTiep.trenMay("lập kế hoạch ôn thi 3 ngày", dap).any { it.nhan.startsWith("Nhắc tôi") })
        assertTrue(BuocTiep.trenMay("giải thích giúp", "Việc này cần một AI bên ngoài. Mở Thêm → Kết nối của tôi để nối.").isEmpty())
    }
}
