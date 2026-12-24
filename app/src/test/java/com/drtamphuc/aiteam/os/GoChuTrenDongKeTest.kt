package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.GiayTrang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gõ trên giấy kẻ: hàng chữ nằm đúng trên dòng kẻ ngay dưới chỗ chạm. */
class GoChuTrenDongKeTest {
    private val buoc = GiayTrang.BUOC_DONG.toFloat() / GiayTrang.KHO_CAO
    private fun dongKeTuDinh(k: Int) = (GiayTrang.KHO_CAO - 60 - k * GiayTrang.BUOC_DONG).toFloat() / GiayTrang.KHO_CAO

    @Test fun chamGiuaHaiDongThiChuNamTrenDongBenDuoi() {
        // dòng 5 từ dưới lên nằm ở dongKeTuDinh(5); chạm cao hơn nó chút (nằm giữa dòng 5 và 6)
        val cham = dongKeTuDinh(5) - buoc * 0.4f
        val dinh = GiayTrang.dinhHangChu(cham, GiayTrang.Kieu.KE)
        assertEquals(dongKeTuDinh(5) - buoc, dinh, 0.0005f) // đáy hàng chữ chạm đúng dòng 5
    }

    @Test fun chamSatDuoiDongThiChuVeDongSau() {
        val cham = dongKeTuDinh(5) + buoc * 0.2f // vừa lọt qua dòng 5, thuộc hàng trên dòng 4
        val dinh = GiayTrang.dinhHangChu(cham, GiayTrang.Kieu.KE)
        assertEquals(dongKeTuDinh(4) - buoc, dinh, 0.0005f)
    }

    @Test fun chamSatDayTrangKhongTrànRaNgoai() {
        val dinh = GiayTrang.dinhHangChu(0.999f, GiayTrang.Kieu.KE)
        assertTrue(dinh + buoc <= 1f + 0.0005f)
    }

    @Test fun chamSatDinhTrangKhongAm() {
        assertTrue(GiayTrang.dinhHangChu(0.0f, GiayTrang.Kieu.KE) >= 0f)
    }

    @Test fun giayTronHoacChamLayChoChamLamGiuaHang() {
        val dinh = GiayTrang.dinhHangChu(0.5f, GiayTrang.Kieu.TRON)
        assertEquals(0.5f - buoc / 2, dinh, 0.0005f)
        assertEquals(0.5f - buoc / 2, GiayTrang.dinhHangChu(0.5f, GiayTrang.Kieu.CHAM), 0.0005f)
        assertEquals(0.5f - buoc / 2, GiayTrang.dinhHangChu(0.5f, null), 0.0005f)
    }

    @Test fun gianDongGiayTrangChatVaGiayKeKhopBuocDong() {
        val (coKe, caoKe) = GiayTrang.thongSoChu(28f, GiayTrang.Kieu.KE)
        assertEquals(28f, caoKe, 0.05f)
        assertTrue("Chữ trên giấy kẻ phải to rõ (>= 70% bước dòng)", coKe / caoKe >= 0.70f)

        val (coTron, caoTron) = GiayTrang.thongSoChu(28f, GiayTrang.Kieu.TRON)
        assertTrue("Giãn dòng giấy trắng phải gọn (<= 1.38x), không cách xa chữ", caoTron / coTron <= 1.38f)
        assertTrue("Giãn dòng giấy trắng không dính chữ (>= 1.25x)", caoTron / coTron >= 1.25f)
    }
}
