package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.launcher.ChamTin
import org.junit.Assert.assertEquals
import org.junit.Test

class ChamTinTest {
    @Test fun chamDungLucCoTinVaHetKhiDaXem() {
        ChamTin.den("1", "zalo", true); ChamTin.den("2", "zalo", true); ChamTin.den("3", "mail", true); ChamTin.den("4", "nhac", false)
        assertEquals(setOf("zalo", "mail"), ChamTin.goi)
        ChamTin.di("1", tuAn = false); assertEquals("còn một tin Zalo", setOf("zalo", "mail"), ChamTin.goi)
        ChamTin.di("3", tuAn = true); assertEquals("PAOS tự ẩn, người dùng chưa xem", setOf("zalo", "mail"), ChamTin.goi)
        ChamTin.di("3", tuAn = false); assertEquals(setOf("zalo"), ChamTin.goi)
        ChamTin.daMo("zalo"); assertEquals(emptySet<String>(), ChamTin.goi)
    }
}
