package com.drtamphuc.aiteam.os.hoc

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.ngay.HopLich
import com.drtamphuc.aiteam.os.ui.NutVaoLop
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Buổi thật 22/12: "Lịch trực tuyến: Nội cơ sở II (26221MD324502)", 13:00–16:40, lịch vẫn ghi Phòng 12.2B. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HocTrucTuyenTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()
    private val z = ZoneId.of("Asia/Ho_Chi_Minh")
    private val n = LocalDate.of(2026, 12, 22)
    private fun ms(h: Int, m: Int) = n.atTime(h, m).atZone(z).toInstant().toEpochMilli()
    private val that = LichMay.SuKien(ms(13, 0), ms(16, 40), "Lịch trực tuyến: Nội cơ sở II (26221MD324502)", false, "Phòng 12.2B (Cơ Sở 1)", "Tiết: 6 - 9")
    private val muc = LichGoogle.chuyen(listOf(that), false, z).single()
    private val nhip = NhipHoc(emptyList(), listOf(muc))

    @Test fun tachDungTenMonMaLopVaTrucTuyen() {
        assertEquals("Nội cơ sở II", muc.mon); assertEquals("26221MD324502", muc.ma); assertTrue(muc.truc)
        val t = LichTruong.tach("Lịch học: Nội cơ sở II (26221MD324502)"); assertEquals("Nội cơ sở II", t.mon); assertFalse(t.truc)
        assertEquals("Học thuyết Âm dương", LichTruong.tach("Học thuyết Âm dương").mon)
        assertEquals("", LichGoogle.chuyen(listOf(that.copy(noi = "Phòng")), false, z).single().noi)
    }

    @Test fun nhacTruoc30Phut5PhutVaSauKhiHoc() {
        val a = nhip.mocKe(n.atTime(9, 0))!!; assertEquals(n.atTime(12, 30), a.luc)
        val b = nhip.mocKe(a.luc)!!; assertEquals(n.atTime(12, 55), b.luc)
        val c = nhip.mocKe(b.luc)!!; assertEquals(n.atTime(16, 45), c.luc)
        fun cau(l: LocalDateTime) = NhacHoc.cau(muc.mon, muc.buoi().cho(), a.den, l, true, 220)
        assertEquals("Còn 30 phút: Nội cơ sở II", cau(a.luc)!!.first)
        assertTrue(cau(a.luc)!!.second.contains("Học trực tuyến") && cau(a.luc)!!.second.contains("Vào lớp"))
        assertEquals("Vừa học xong: Nội cơ sở II", cau(c.luc)!!.first)
        assertNull(cau(n.atTime(14, 0)))
    }

    @Test fun traLoiNoiRoHocTrucTuyen() {
        val t = HoiHoc.traLoi("hom nay toi co lich hoc gi", nhip, n.atTime(12, 0))!!
        assertTrue(t, t.contains("Nội cơ sở II · Học trực tuyến (lịch vẫn ghi Phòng 12.2B (Cơ Sở 1))") && t.contains("One Uni"))
        assertFalse(t, t.contains("26221MD"))
    }

    @Test fun danLienKetMotLanDungChoCaMon() {
        assertEquals("", VaoLop.link(app, "Nội cơ sở II"))
        val l = VaoLop.locLink("Lớp mình vào https://example.com/a hoặc https://meet.google.com/abc-defg-hij nhé.")
        assertEquals("https://meet.google.com/abc-defg-hij", l)
        assertEquals("", VaoLop.locLink("javascript:alert(1) http://meet"))
        VaoLop.luu(app, "Nội cơ sở II", l)
        assertEquals(l, VaoLop.intent(app, "nội cơ sở ii")!!.dataString)
        val sk = LichGoogle.boTrung(listOf(that), nhip.suKien(n, z) { VaoLop.link(app, it) })
        assertEquals("Nội cơ sở II", sk.single().tieu)
        assertEquals("thẻ họp trực tuyến nhận ra lớp", l, HopLich.sapToi(sk, ms(12, 40)).single().link)
        VaoLop.luu(app, "Nội cơ sở II", ""); assertNull(VaoLop.intent(app, "Nội cơ sở II"))
    }

    @Test fun nangCapKhongBaoNhamLichThayDoi() {
        app.getSharedPreferences("paos_lich_truong", 0).edit().putString("ds", JSONArray().put(JSONObject().put("d", n.toString()).put("b", 780).put("k", 1000)
            .put("m", that.tieu).put("n", that.noi).put("t", false).put("h", "").put("x", false)).toString()).apply()
        assertEquals(listOf(muc), LichTruong.tai(app))
        assertEquals(emptyList<String>(), LichTruong.gop(LichTruong.tai(app), listOf(muc), n, n..n.plusDays(59)).doi)
        assertEquals("chuyển sang học tại Phòng 12.2B (Cơ Sở 1)", LichTruong.gop(listOf(muc), listOf(muc.copy(truc = false)), n).doi.single().substringAfter(": "))
    }

    @Test fun chuaCoLienKetThiMoiDan() {
        compose.setContent { OsTheme { NutVaoLop("Nội cơ sở II") } }
        compose.onNodeWithText("Dán liên kết lớp").assertExists(); compose.onNodeWithText("Vào lớp").assertDoesNotExist()
    }

    @Test fun lichCoSanPhongTeamsThiKhongPhaiDan() {
        val teams = "https://teams.microsoft.com/l/meetup-join/19%3ameeting_abc/0?context=x"
        val m = LichGoogle.chuyen(listOf(that.copy(moTa = "Tiết: 6 - 9\n$teams\n$teams")), false, z).single()
        assertEquals(teams, m.link); assertEquals(teams, VaoLop.intent(app, m.mon, m.buoi().link)!!.dataString)
        LichTruong.nhap(app, listOf(m), nay = n); assertEquals(m, LichTruong.tai(app).single())
        assertEquals("thêm liên kết không phải đổi lịch", emptyList<String>(), LichTruong.gop(listOf(muc), listOf(m), n, n..n.plusDays(59)).doi)
        assertEquals(teams, HopLich.sapToi(NhipHoc(emptyList(), listOf(m)).suKien(n, z), ms(12, 40)).single().link)
    }

    @Test fun hoiNhieuYVaVaoLop() {
        val teams = "https://teams.microsoft.com/l/meetup-join/19%3ameeting_abc/0"
        val h = NhipHoc(emptyList(), LichGoogle.chuyen(listOf(that.copy(moTa = teams)), false, z)); val luc = n.atTime(12, 50)
        val d = HoiHoc.traLoi("chieu nay toi hoc mon gi, may gio, vao lop bang cach nao", h, luc)!!
        assertTrue(d, d.contains("Nội cơ sở II") && d.contains("[Vào lớp]($teams)") && !d.contains("One Uni"))
        assertNull(HoiHoc.traLoi("chiều nay học môn gì, soạn giúp tôi đề cương", h, luc))
        assertEquals(1, HoiHoc.vaoLop("vào lớp", h, luc)!!.size); assertEquals(0, HoiHoc.vaoLop("Vào lớp học ngay", h, n.atTime(8, 0))!!.size)
        assertNull(HoiHoc.vaoLop("vào lớp cần chuẩn bị gì", h, luc))
    }
    @Test fun timHiuBoChuThua() {
        for ((a, b) in listOf("bai ve cham cuu" to "cham cuu", "bài giảng về châm cứu" to "châm cứu", "huyệt hợp cốc" to "huyệt hợp cốc", "tài liệu" to "tài liệu", "bài thuốc tứ vật" to "bài thuốc tứ vật")) assertEquals(b, HiuTmc.chuDe(a))
    }

    @Test fun cauTinhCoChuThiDeAiTraLoi() {
        val luat = com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen
        assertNull(luat.phanTich("tính liều paracetamol 15mg/kg cho bé 12kg")); assertEquals("tinh", luat.phanTich("tính 12*(3+4)")!!.ten)
    }

    @Test fun themViecCoGioThiCoHanDungGio() {
        val g = com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen.phanTich("them viec doc lai bai suy tim toi nay 20h", java.time.LocalDate.of(2026, 12, 25))!!
        assertEquals("doc lai bai suy tim", g.thamSo["tieu_de"]); assertEquals("2026-12-25 20:00", g.thamSo["han"])
    }
}
