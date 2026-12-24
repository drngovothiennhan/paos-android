package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.DichThongBao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Chạm thông báo PAOS phải mở đúng nơi chứa nội dung (dạng đường dẫn lấy từ sổ thông báo thật trên máy chủ). */
class DichThongBaoTest {
    @Test fun viecPaos() {
        assertEquals(DichThongBao.Dich(Screen.TEAM, "mxmt0cfgok3"), DichThongBao.dich("/#/c/mxmt0cfgok3"))
        assertEquals("aiteam://os/team?c=mxmt0cfgok3", DichThongBao.uri("/#/c/mxmt0cfgok3"))
    }
    @Test fun duyetVaTep() {
        assertEquals(Screen.APPROVALS, DichThongBao.dich("/cong-duyet.html")?.man)
        assertEquals(Screen.OFFICE, DichThongBao.dich("/#/files?open=bao-cao.docx")?.man)
        assertEquals("aiteam://os/duyet", DichThongBao.uri("/cong-duyet.html"))
    }
    @Test fun khongCoNoiRieng() {
        assertNull(DichThongBao.dich("/"))
        assertNull(DichThongBao.dich("/?tro-ly=mua%3Amua2026-12-14c"))
        assertNull(DichThongBao.dich(null))
        assertEquals("aiteam://os/inbox", DichThongBao.uri("/"))
    }
}
