package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.NghiMat
import com.drtamphuc.aiteam.os.ngay.NghiMat.Luot
import com.drtamphuc.aiteam.os.ngay.NghiMat.Moc
import com.drtamphuc.aiteam.os.ngay.NguonViec
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class NghiMatTest {
    private val f = "com.facebook.katana"; private val y = "com.google.android.youtube"
    private fun m(p: Int, g: String, mo: Boolean) = Moc(p * 60_000L, g, mo)
    private fun l(ds: List<Moc>, p: Int) = NghiMat.lienMach(ds, p * 60_000L)
    private fun t(h: Int) = LocalDateTime.of(2026, 12, 22, h, 0)

    @Test fun demLienMachVaTachKhiNghi() {
        assertEquals(Luot(50, "Facebook"), l(listOf(m(0, f, true)), 50))
        // Rời 2 phút xem Zalo rồi quay lại vẫn là một mạch; không tính phút ở Zalo
        assertEquals(Luot(48, "Facebook"), l(listOf(m(0, f, true), m(30, f, false), m(30, "com.zing.zalo", true), m(32, "com.zing.zalo", false), m(32, f, true)), 50))
        // Nghỉ 20 phút: đếm lại từ đầu
        assertEquals(Luot(10, "YouTube"), l(listOf(m(0, f, true), m(30, f, false), m(50, y, true)), 60))
        // Đã tắt máy lâu thì không còn đang lướt
        assertNull(l(listOf(m(0, f, true), m(30, f, false)), 60)); assertNull(l(emptyList(), 60))
    }

    @Test fun nhacVuaDu() {
        val x = Luot(50, "TikTok")
        assertTrue(NghiMat.nenNhac(x, t(20), null, 0)); assertFalse(NghiMat.nenNhac(x.copy(phut = 44), t(20), null, 0)); assertTrue(NghiMat.nenNhac(x.copy(phut = 30), t(23), null, 0))
        assertFalse(NghiMat.nenNhac(x, t(20), t(19), 1)); assertFalse(NghiMat.nenNhac(x, t(20), t(10), 3)); assertFalse(NghiMat.nenNhac(null, t(20), null, 0))
        assertTrue(NghiMat.loi(x, "sếp", t(23), "Ngoại cơ sở II lúc 13:00").second.contains("mai còn Ngoại cơ sở II"))
    }

    @Test fun kenhHayXemKhongDemTrungVideo() {
        var s: String? = null
        repeat(9) { s = NghiMat.themKenh(s, "A", "cùng video") }; assertNull(NghiMat.hayXem(s))
        (1..4).forEach { s = NghiMat.themKenh(s, "B", "video $it") }; assertEquals("B", NghiMat.hayXem(s)); assertNull(NghiMat.hayXem("hỏng"))
        (1..80).forEach { s = NghiMat.themKenh(s, "k$it", "v") }; assertEquals("B", NghiMat.hayXem(s))
    }

    @Test fun deNghiLamGiupDungLoai() {
        fun v(loai: String) = NguonViec.Muc("1", "Nộp báo cáo quý", "2026-12-24", false, "Cô Lan", "zalo", "", "", true, loai, "số liệu khám")
        assertTrue(NguonViec.lamGiup(v("bao-cao"))!!.second.let { "24/12/2026" in it && "số liệu khám" in it })
        assertTrue("Cô Lan" in NguonViec.lamGiup(v("tham-hoi"))!!.second)
        assertNull(NguonViec.lamGiup(v("chi-phi"))); assertNull(NguonViec.lamGiup(v("khac")))
    }
}
