package com.drtamphuc.aiteam.os

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VienNoiTest {
    @Test fun uuTienGhiAmRoiChoDuyetRoiDangLam() {
        assertEquals("●  Ghi âm 04:12  ›", VienNoi.noiDung(252, false, 2, 3))
        assertEquals("❚❚  Tạm dừng 1:00:05  ›", VienNoi.noiDung(3605, true, 0, 0))
        assertEquals("✦  2 việc chờ duyệt  ›", VienNoi.noiDung(-1, false, 2, 3))
        assertEquals("●  Đang làm 3 việc  ›", VienNoi.noiDung(-1, false, 0, 3))
        assertNull(VienNoi.noiDung(-1, false, 0, 0))
    }

    @Test fun chamMoDungNoi() {
        assertEquals("paos://os/record", VienNoi.dich(VienNoi.loai(10, 1, 1)))
        assertEquals("paos://os/duyet", VienNoi.dich(VienNoi.loai(-1, 1, 1)))
        assertEquals("paos://os/team", VienNoi.dich(VienNoi.loai(-1, 0, 1)))
    }

    @Test fun tinKetQuaThanhVienXem() {
        assertEquals("✦  Xong báo cáo · Xem", VienNoi.noiDung(-1, false, 0, 0, "Xong báo cáo"))
        assertEquals("✦  Biên bản họp on… · Xem", VienNoi.noiDung(-1, false, 0, 0, "Biên bản họp online 21/12"))
        assertEquals("●  Đang làm 1 việc  ›", VienNoi.noiDung(-1, false, 0, 1, "Xong báo cáo"))
        assertTrue(VienNoi.laTinKetQua("aiteam://os/team?id=1"))
        assertTrue(VienNoi.laTinKetQua("aiteam://os/office"))
        assertFalse(VienNoi.laTinKetQua("pkg:com.zing.zalo/team"))
        assertFalse(VienNoi.laTinKetQua(""))
    }

    @Test fun bongChiTuTatKhiKhongConViecDangDienRa() {
        assertTrue(VienNoi.conSong(VienNoi.GHI_AM, "ghi-am:5", null))
        assertTrue(VienNoi.conSong(VienNoi.CHO_DUYET, "cho-duyet:2", "cho-duyet:1"))
        assertFalse(VienNoi.conSong(VienNoi.CHO_DUYET, "cho-duyet:2", "cho-duyet:2"))
        assertFalse(VienNoi.conSong(VienNoi.XONG, "xong:a", null))
        assertFalse(VienNoi.conSong(null, "null:null", null))
    }

    @Test fun vuotThuGon() {
        assertTrue(VienNoi.vuotThuGon(120f, 200))
        assertFalse(VienNoi.vuotThuGon(20f, 200))
        assertTrue(VienNoi.vuotThuGon(-120f, 200))
        assertEquals("00:00", VienNoi.dongHo(-5))
    }
}
