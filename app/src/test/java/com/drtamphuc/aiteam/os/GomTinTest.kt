package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.GomTin
import com.drtamphuc.aiteam.os.ngay.GomTin.Muc
import com.drtamphuc.aiteam.os.ngay.GomTin.Tin
import org.junit.Assert.*
import org.junit.Test

class GomTinTest {
    private val ds = listOf(
        Tin("a", "TikTok", "Virgo", "đã thích bài đăng của bạn", 50, false),
        Tin("b", "Zalo", "Lớp Y4", "Mai nộp báo cáo trước 17h", 40, false),
        Tin("c", "Zalo", "Lớp Y4", "Ai chưa nộp báo lớp trưởng", 45, false),
        Tin("d", "Zalo", "Hoàng", "E mún nc", 60, false),
        Tin("e", "Shopee", "Flash sale", "Giảm giá 50%", 70, false),
        Tin("f", "Facebook", "HIU", "Bạn có thông báo mới.", 30, false),
    )
    @Test fun gomTheoNguoiVaXepMuc() {
        val n = GomTin.gom(ds)
        assertEquals(5, n.size)
        assertEquals("Lớp Y4", n[0].dau.tieu); assertEquals(Muc.CAN, n[0].muc); assertEquals(listOf("c", "b"), n[0].tin.map { it.khoa })
        assertEquals(Muc.THUONG, n[1].muc); assertEquals("d", n[1].dau.khoa)
        assertEquals(listOf("e", "a", "f"), n.drop(2).onEach { assertEquals(Muc.PHU, it.muc) }.map { it.dau.khoa })
    }
    @Test fun daXemThiKhongConGap() {
        val n = GomTin.gom(ds.map { it.copy(daXem = true) }); assertTrue(n.none { it.muc == Muc.CAN }); assertEquals("Không có gì mới.", GomTin.tom(n))
    }
    @Test fun cauTom() {
        assertEquals("1 mục cần xem trước: Lớp Y4.", GomTin.tom(GomTin.gom(ds)))
        assertTrue(GomTin.tom(GomTin.gom(ds.filter { it.nguon != "Zalo" })).startsWith("Không có tin gấp. 3 tin mới"))
    }
    @Test fun khongTieuDeThiKhongGopNham() { assertEquals(2, GomTin.gom(listOf(Tin("x", "Zalo", "", "a", 1, false), Tin("y", "Zalo", "", "b", 2, false))).size) }
}
