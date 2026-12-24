package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.DichMay
import com.drtamphuc.aiteam.os.ui.DichMan
import com.drtamphuc.aiteam.os.ui.NgheLoi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DichVaNgheTest {
    @Test fun doanThuTieng() {
        assertEquals("vi", DichMay.doan("Nộp báo cáo thực hành Dược liệu"))
        assertEquals("en", DichMay.doan("The patient has loss of appetite and fatigue"))
        assertEquals("zh", DichMay.doan("补中益气汤 主治脾胃气虚"))
        assertEquals("ja", DichMay.doan("これはテストです"))
        assertEquals("ko", DichMay.doan("안녕하세요 반갑습니다"))
    }
    @Test fun tieuDeNganVanDuocDich() {
        for (s in listOf("Weekly study plan", "Settings", "Case report")) assertFalse(s, DichMay.dungTieng(s, "vi"))
        assertTrue(DichMay.dungTieng("Kế hoạch ôn thi tuần này", "vi")); assertTrue(DichMay.dungTieng("The plan is ready", "en"))
    }
    @Test fun boQuaSoVaDiaChi() {
        for (s in listOf("12:30", "85%", "a", "https://hiutmc.com", "ten@mail.com", "hiutmc.com/bai")) assertFalse(s, DichMay.canDich(s))
        assertTrue(DichMay.canDich("Send")); assertTrue(DichMay.canDich("脾虚"))
    }
    @Test fun chiMoiDichKhiCoChuNuocNgoai() {
        val h = com.drtamphuc.aiteam.os.ngay.NhoNhanh::nenDich
        assertTrue(h("The patient has loss of appetite, fatigue and loose stools after meals."))
        assertFalse(h("Sinh viên nộp báo cáo thực hành Dược liệu cho lớp trưởng trong tuần này."))
        assertFalse(h("Settings OK")); assertFalse(h(""))
    }
    @Test fun ghepCau() {
        var s = ""
        for (c in listOf("hôm nay học bài tỳ hư", "Hôm nay học bài tỳ hư", "biểu hiện ăn kém", "")) s = NgheLoi.ghep(s, c)
        assertEquals("Hôm nay học bài tỳ hư. Biểu hiện ăn kém", s)
        assertEquals("Xong chưa? Rồi", NgheLoi.ghep("Xong chưa?", "rồi"))
    }
    @Test fun noiDeNhoHieuNgayGio() {
        val v = NgheLoi.hieu("nhắc tôi nộp báo cáo lúc 8 giờ sáng mai")
        assertNotNull(v); assertTrue(v!!.han, v.han.endsWith("08:00")); assertTrue(v.ten, v.ten.startsWith("Nộp báo cáo"))
        assertNull(NgheLoi.hieu("xe gửi ở tầng hầm B2 cột 14"))
    }
    @Test fun ghepBanDichTheoSo() {
        assertEquals(listOf("Một", "hai cũ", "Ba"), DichMan.tachDong("1| Một\n3| Ba", listOf("một cũ", "hai cũ", "ba cũ")))
        assertEquals(listOf("a", "b"), DichMan.tachDong("Xin lỗi, tôi không dịch được", listOf("a", "b")))
    }

    @Test fun thuatNguYKhongDichThanhNghiaThuong() {
        val f = com.drtamphuc.aiteam.os.ai.DichMay::chinhY
        org.junit.Assert.assertEquals("Mang theo một bản in của báo cáo ca bệnh.", f("Bring a printed copy of the case report.", "Mang theo một bản in của báo cáo vụ án."))
        org.junit.Assert.assertEquals("Báo cáo ca bệnh", f("Case Report", "Báo cáo vụ án"))
        org.junit.Assert.assertEquals("Báo cáo vụ án", f("Police report", "Báo cáo vụ án"))
    }
}
