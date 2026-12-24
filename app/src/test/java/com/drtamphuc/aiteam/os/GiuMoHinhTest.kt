package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.GiuMoHinh
import com.drtamphuc.aiteam.os.ai.GiuMoHinh.Nen
import org.junit.Assert.*
import org.junit.Test

class GiuMoHinhTest {
    private val gb = 1_000_000_000L
    @Test fun vaoNenConDuBoNhoThiChuaNha() {
        assertEquals("màn khuất là hẹn trả: có dịch vụ thường trực thì không bao giờ có mức 40", Nen.HEN, GiuMoHinh.vaoNen(true, 20, 5 * gb, 15 * gb, false))
        assertEquals(Nen.GIU, GiuMoHinh.vaoNen(true, 15, 5 * gb, 15 * gb, false)); assertEquals(Nen.NHA, GiuMoHinh.vaoNen(true, 20, 5 * gb, 15 * gb, true))
        assertEquals("Android 14+ báo mức 40 mỗi lần vào nền", Nen.HEN, GiuMoHinh.vaoNen(true, 40, 5 * gb, 15 * gb, false))
    }
    @Test fun thieuBoNhoThiNhaNgay() {
        assertEquals(Nen.NHA, GiuMoHinh.vaoNen(true, 40, 5 * gb, 15 * gb, true))
        assertEquals(Nen.NHA, GiuMoHinh.vaoNen(true, 40, 1 * gb, 15 * gb, false))
        assertEquals(Nen.NHA, GiuMoHinh.vaoNen(true, 80, 5 * gb, 15 * gb, false))
    }
    @Test fun tatNapSanThiNhaKhiAnApp() {
        assertEquals(Nen.NHA, GiuMoHinh.vaoNen(false, 20, 9 * gb, 15 * gb, false))
        assertEquals(Nen.GIU, GiuMoHinh.vaoNen(false, 10, 9 * gb, 15 * gb, false))
    }
    @Test fun giuHaiMoHinhChiKhiMayRong() {
        val pro = 2_588_147_712L
        assertTrue(GiuMoHinh.giuHai(pro, 7 * gb, 15 * gb, false))
        assertFalse("RAM 8 GB", GiuMoHinh.giuHai(pro, 6 * gb, 8 * gb, false))
        assertFalse("máy 12 GB: chỉ một mô hình", GiuMoHinh.giuHai(pro, 9 * gb, 12 * gb, false))
        assertFalse("còn trống ít", GiuMoHinh.giuHai(pro, 4 * gb, 15 * gb, false))
        assertFalse(GiuMoHinh.giuHai(pro, 9 * gb, 15 * gb, true))
    }
}
