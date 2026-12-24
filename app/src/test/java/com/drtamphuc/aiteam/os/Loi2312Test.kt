package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.BuocTiep
import com.drtamphuc.aiteam.os.ui.DinhKem
import org.junit.Assert.*
import org.junit.Test

/** Lỗi gặp khi dùng thật trên ba máy tối 23/12. */
class Loi2312Test {
    private val ve = "https://ai.drtamphuc.com/api/google/callback?state=paos_ws_abc&iss=https://accounts.google.com&code=4/0x&scope=email"
    @Test fun googleTraVeThiAppTuDiNot() {
        assertTrue(LienKet.veTuGoogle(ve))
        assertTrue(LienKet.veTuGoogle("https://ai.drtamphuc.com/api/google/callback?code=1&state=paos_ws_abc"))
        listOf(null, "", "https://ai.drtamphuc.com/", "https://ai.drtamphuc.com/api/google/callback?state=khac&code=1",
            "https://evil.com/api/google/callback?state=paos_ws_abc", "http://ai.drtamphuc.com/api/google/callback?state=paos_ws_abc").forEach { assertFalse(it.toString(), LienKet.veTuGoogle(it)) }
    }
    @Test fun layDungLienKetTuTrangMayChu() {
        val tk = "a".repeat(43)
        assertEquals("aiteam://cong-dong?token=$tk", LienKet.lienKetVao("<a href=\"intent://cong-dong?token=$tk#Intent;scheme=aiteam;end\">"))
        assertEquals("aiteam://cong-dong?token=$tk&g_code=${"b".repeat(32)}", LienKet.lienKetVao("aiteam://cong-dong?token=$tk&g_code=${"b".repeat(32)}\""))
        assertNull(LienKet.lienKetVao("<p>Phiên đăng nhập Google đã hết hạn.</p>"))
    }
    @Test fun datNhacXongKhongMoiVietLai() {
        assertTrue(BuocTiep.goiY("nhac toi sang mai luc 7h15 thu may in", "Em giữ rồi: Thu may in, mai 07:15. Tới lúc em nhắc sếp.", emptyList()).isEmpty())
        assertTrue(BuocTiep.goiY("huy nhac thu may in", "Em huỷ rồi: thu may in. Việc vẫn còn trong sổ. Nhắn trả lại như cũ nếu em hiểu nhầm.", emptyList()).isEmpty())
        assertEquals("Ngắn hơn", BuocTiep.goiY("soạn thư xin nghỉ", "Kính gửi thầy, em xin phép nghỉ buổi học ngày mai vì bận trực ở trạm.", emptyList()).first().nhan)
    }
    @Test fun khongLoDuongDanTep() {
        assertEquals("Em đã soạn đơn.", DinhKem.boDongTep("Em đã soạn đơn.\n\n**ketqua/Don_xin_nghi_phep_1_ngay.docx**"))
        assertEquals("Em làm xong rồi, tệp ở ngay dưới.", DinhKem.boDongTep("ketqua/a.docx"))
        assertEquals("Chào sếp", DinhKem.boDongTep("Chào sếp"))
    }
    @Test fun tenViecTrongNgoacVuong() {
        val m = com.drtamphuc.aiteam.os.ui.TuChay.Muc("1", "07:15", "daily", null, "nhac", "[Viec gan han moi sang] Chi doc so cam ket, liet ke toi da 3 viec", true)
        assertEquals("Viec gan han moi sang", com.drtamphuc.aiteam.os.ui.TuChay.tieu(m).first)
    }
    @Test fun loiChaoTachHaiDong() {
        val d = com.drtamphuc.aiteam.os.ui.DayLine
        assertEquals("Chào buổi tối" to "Sếp Nhân", d.tachLoiChao("Chào buổi tối, sếp Nhân"))
        assertEquals("" to "Chuẩn bị vào lớp nhé", d.tachLoiChao("Chuẩn bị vào lớp nhé"))
        assertEquals("" to "Chào, ", d.tachLoiChao("Chào, "))
    }
}
