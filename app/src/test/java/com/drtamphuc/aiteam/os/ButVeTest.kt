package com.drtamphuc.aiteam.os

import androidx.compose.ui.geometry.Offset
import com.drtamphuc.aiteam.os.ui.ButVe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bút cảm ứng: nét mượt, đọc lực nhấn, tẩy theo đoạn nét, ngón tay chỉ để cuộn khi đã có bút. */
class ButVeTest {
    private val goc = listOf(Offset(0.1f, 0.1f), Offset(0.3f, 0.5f), Offset(0.5f, 0.1f), Offset(0.7f, 0.5f))

    @Test fun lamMuotGiuHaiDauVaNoiDemDiem() {
        val (d, l) = ButVe.lamMuot(goc, listOf(0.2f, 0.4f, 0.6f, 0.8f))
        assertEquals(goc.first(), d.first()); assertEquals(goc.last(), d.last())
        assertTrue(d.size > goc.size)
        assertEquals(d.size, l.size)
        assertEquals(0.2f, l.first(), 0.001f); assertEquals(0.8f, l.last(), 0.001f)
        // Chaikin cắt góc nhọn: không điểm nào ra ngoài khung bao của nét gốc.
        assertTrue(d.all { it.x in 0.1f..0.7f && it.y in 0.1f..0.5f })
    }

    @Test fun lamMuotNetNganThiGiuNguyen() {
        val hai = listOf(Offset(0f, 0f), Offset(1f, 1f))
        assertEquals(hai, ButVe.lamMuot(hai, emptyList()).first)
    }

    @Test fun lamMuotBoDiemTrungVaKhongLechLuc() {
        val d = listOf(Offset(0.2f, 0.2f), Offset(0.2f, 0.2f), Offset(0.4f, 0.2f), Offset(0.4f, 0.2f), Offset(0.6f, 0.3f))
        val (kq, l) = ButVe.lamMuot(d, listOf(0.1f, 0.2f, 0.3f, 0.4f, 0.5f))
        assertEquals(kq.size, l.size)
        assertTrue(kq.zipWithNext().none { (a, b) -> a == b })
    }

    @Test fun ngonTayChiBiBoQuaKhiDaCoBut() {
        assertTrue(ButVe.boQuaNgon(chiBut = true, con = ButVe.Con.NGON))
        assertFalse(ButVe.boQuaNgon(chiBut = true, con = ButVe.Con.BUT))
        assertFalse(ButVe.boQuaNgon(chiBut = true, con = ButVe.Con.DAU_TAY))
        assertFalse(ButVe.boQuaNgon(chiBut = false, con = ButVe.Con.NGON))
        assertFalse(ButVe.boQuaNgon(chiBut = true, con = ButVe.Con.CHUOT))
    }

    @Test fun dayNetTangTheoLucVaKhongLucThiGiuNguyen() {
        val nhe = ButVe.day(0.004f, 0.1f); val manh = ButVe.day(0.004f, 0.9f)
        assertTrue(nhe < 0.004f && manh > 0.004f)
        assertEquals(0.004f, ButVe.day(0.004f, null), 0f)
    }

    @Test fun chuThuanBoDauMarkdownVaLayTieuDeNgan() {
        val t = com.drtamphuc.aiteam.os.util.GuiKeep.chuThuan("## Tạng Tâm\n\n\n\n- **Thần minh**: ý thức\n_ghi chú_")
        assertEquals("Tạng Tâm\n\n- Thần minh: ý thức\nghi chú", t)
        assertEquals("Nội cơ II", com.drtamphuc.aiteam.os.util.GuiKeep.tieuDeNgan("Cuộc họp: Nội cơ II", "x"))
        assertEquals("Ý đầu", com.drtamphuc.aiteam.os.util.GuiKeep.tieuDeNgan("", "# Ý đầu\nkhác"))
    }
}
