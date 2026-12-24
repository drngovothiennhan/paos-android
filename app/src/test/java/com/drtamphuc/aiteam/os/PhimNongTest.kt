package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.DemPhim
import com.drtamphuc.aiteam.os.ngay.DemPhim.Ket
import com.drtamphuc.aiteam.os.ngay.PhimNong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhimNongTest {
    /** Nhấn n lần cách nhau [cach] ms, trả kết quả từng lần nhả. */
    private fun nhan(d: DemPhim, n: Int, cach: Long = 180, tu: Long = 10_000): List<Ket> = (0 until n).map { d.xuong(tu + it * cach); d.len(tu + it * cach + 60) }

    @Test fun motLanVanLaAmLuong() = assertEquals(listOf(Ket.KHONG), nhan(DemPhim(true, true), 1))
    @Test fun haiLanDoiXemCoLanBa() = assertEquals(listOf(Ket.KHONG, Ket.CHO), nhan(DemPhim(true, true), 2))
    @Test fun haiLanLamNgayKhiKhongGanBaLan() = assertEquals(listOf(Ket.KHONG, Ket.HAI), nhan(DemPhim(true, false), 2))
    @Test fun baLan() = assertEquals(listOf(Ket.KHONG, Ket.CHO, Ket.BA), nhan(DemPhim(true, true), 3))
    @Test fun chiGanBaLanThiHaiLanVanLaAmLuong() = assertEquals(listOf(Ket.KHONG, Ket.KHONG, Ket.BA), nhan(DemPhim(false, true), 3))
    @Test fun nhanChamLaTungLanRieng() = assertEquals(List(4) { Ket.KHONG }, nhan(DemPhim(true, true), 4, cach = 700))
    @Test fun giamAmLuongNhieuNacKhongGoiNhamLienTuc() {
        // Nhấn nhanh 6 nấc: gọi đúng hai lượt "3 lần", không gọi thêm lượt nào ở giữa.
        assertEquals(2, nhan(DemPhim(true, true), 6).count { it == Ket.BA })
    }
    @Test fun khongGanGiThiKhongDungToi() = assertEquals(List(3) { Ket.KHONG }, nhan(DemPhim(false, false), 3))
    @Test fun lanDauCuaChuoiMoiDuocBao() {
        val d = DemPhim(true, true)
        assertTrue(d.xuong(1000)); d.len(1060); assertFalse(d.xuong(1200)); d.len(1260); d.xoa(); assertTrue(d.xuong(1300))
    }
    @Test fun nhuongPhimChoMayAnh() {
        for (g in listOf("com.android.camera", "com.oppo.camera", "com.google.android.GoogleCamera", "com.sec.android.app.camera")) assertTrue(g, PhimNong.laMayAnh(g))
        assertFalse(PhimNong.laMayAnh("com.zing.zalo"))
    }
}
