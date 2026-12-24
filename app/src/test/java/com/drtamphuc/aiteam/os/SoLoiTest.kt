package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.SoLoi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoLoiTest {
    @Test fun nhanRaLuotHut() {
        assertEquals("chua_lam", SoLoi.loaiCua("Em chưa làm được việc này trên máy.", false))
        assertEquals("loi_tra_loi", SoLoi.loaiCua("", true))
        assertNull(SoLoi.loaiCua("✓ Đã thêm việc.", false))
        assertNull(SoLoi.loaiCua("Bài giảng dài. ".repeat(20) + "chưa làm được", false))
    }

    @Test fun hoiLaiTrongNamPhutMoiTinh() {
        assertTrue(SoLoi.laHoiLai("Mai học gì", 0, "mai học gì?", 60_000))
        assertFalse(SoLoi.laHoiLai("Mai học gì", 0, "mai học gì", 1_000))
        assertFalse(SoLoi.laHoiLai("Mai học gì", 0, "mai học gì", 600_000))
        assertFalse(SoLoi.laHoiLai("ok", 0, "ok", 60_000))
    }

    @Test fun xoaLienLacVaKhongGhiTrung() {
        val a = SoLoi.them(emptyList(), "chua_lam", "gửi cho a@b.com số 0912345678", "x", "2026-12-22")
        assertFalse(a[0].cau.contains("a@b.com")); assertFalse(a[0].cau.contains("0912345678"))
        assertEquals(1, SoLoi.them(a, "chua_lam", "gửi cho a@b.com số 0912345678", "y", "2026-12-22").size)
        assertEquals(2, SoLoi.them(a, "chua_lam", "gửi cho a@b.com số 0912345678", "y", "2026-12-23").size)
    }
}
