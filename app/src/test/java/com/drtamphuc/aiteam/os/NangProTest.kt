package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.NangPro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NangProTest {
    @Test fun deNghiKhiCongKhaiDaGhepMayVaChuaTuChoi() {
        assertTrue(NangPro.nenDeNghi(congKhai = true, daGhepMayChu = true, daTuChoi = false))
        assertFalse(NangPro.nenDeNghi(true, false, false))
        assertFalse(NangPro.nenDeNghi(true, true, true))
        assertFalse(NangPro.nenDeNghi(false, true, false))
    }

    @Test fun baoSauNangChiMotLanKhiChuaGhepMayAo() {
        assertTrue(NangPro.nenBaoSauNang(congKhai = false, daGhepMayChu = false, choBao = true))
        assertFalse(NangPro.nenBaoSauNang(false, true, true))
        assertFalse(NangPro.nenBaoSauNang(false, false, false))
        assertFalse(NangPro.nenBaoSauNang(true, false, true))
    }

    @Test fun danhSachCanMayAoLayTuBanDoTinhNang() {
        val ds = NangPro.viecCanMayAo()
        assertTrue(ds.any { it.contains("Việc PAOS") })
        assertTrue(ds.any { it.contains("Duyệt lệnh") })
        assertEquals(ds.size, ds.distinct().size)
    }
}
