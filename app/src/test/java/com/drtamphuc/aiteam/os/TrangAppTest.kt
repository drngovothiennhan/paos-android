package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.launcher.BoTrang
import com.drtamphuc.aiteam.os.launcher.CheDo
import com.drtamphuc.aiteam.os.launcher.TrangApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TrangAppTest {
    private val c get() = ApplicationProvider.getApplicationContext<Application>()
    private val goc = BoTrang.MAC_DINH
    private fun khongRoi(b: BoTrang) { assertEquals(goc.tatCa.toSet(), b.tatCa.toSet() + b.an); assertEquals(b.tatCa.size, b.tatCa.distinct().size) }
    @Before fun moi() { TrangApp.macDinh(c); CheDo.dat(c, false) }

    @Test fun gomTachChuyenKhongLamRoiUngDung() {
        val g = goc.gom("Quét chữ", "Ghi chú", "Tài liệu").gom("Văn phòng", "Ghi chú")
        assertEquals(listOf("Ghi chú", "Quét chữ", "Văn phòng"), g.trang[0].o.first { it.nhom }.app); khongRoi(g)
        val t = g.tach("Quét chữ").tach("Văn phòng"); assertFalse(t.trang[0].o.any { it.nhom }); khongRoi(t)
        val s = g.chuyenO(0, g.viTri("Ghi chú"), g.trang.size); assertEquals(4, s.trang.size); assertEquals(3, s.trangCua("Quét chữ")); khongRoi(s)
        khongRoi(g.chuyen("Quét chữ", 2)); assertEquals(2, g.chuyen("Quét chữ", 2).trangCua("Quét chữ"))
    }
    @Test fun themBotTrang() {
        var b = goc; repeat(20) { b = b.themTrang() }; assertEquals(BoTrang.TOI_DA, b.trang.size)
        repeat(20) { b = b.botTrang(0) }; assertEquals(1, b.trang.size); khongRoi(b)
    }
    @Test fun anHienVaDoiCho() {
        val a = goc.anDi("Ghi âm"); assertTrue("Ghi âm" in a.an); khongRoi(a); assertEquals(a, a.bu(goc.tatCa))
        assertEquals(a.trang.lastIndex, a.hienLai("Ghi âm").trangCua("Ghi âm")); khongRoi(a.hienLai("Ghi âm"))
        assertEquals("Ghi chú", goc.doiCho(0, 2, 0).trang[0].o[0].app[0]); khongRoi(goc.doiCho(0, 0, 99))
    }
    @Test fun luuDocLaiGiongHet() {
        val b = goc.gom("Quét chữ", "Ghi chú", "Tài liệu").anDi("Ghi âm").themTrang("Của tôi")
        assertEquals(b, BoTrang.doc(b.json())); assertNull(BoTrang.doc("hỏng")); assertNull(BoTrang.doc(null))
    }
    @Test fun banSauThemUngDungThiNoiVaoTrangCuoi() = assertEquals(2, goc.bu(goc.tatCa + "Mới").trangCua("Mới"))

    @Test fun ngheLoiNoi() {
        assertNotNull(TrangApp.lenh(c, "Gom ghi chú với quét chữ thành nhóm Tài liệu")); assertEquals("Tài liệu", TrangApp.bo.trang[0].o.first { it.nhom }.ten)
        assertNotNull(TrangApp.lenh(c, "chuyển studio sang trang 1")); assertEquals(0, TrangApp.bo.trangCua("Studio Video"))
        assertNotNull(TrangApp.lenh(c, "ẩn chợ kỹ năng đi")); assertTrue("Chợ kỹ năng" in TrangApp.bo.an)
        assertNotNull(TrangApp.lenh(c, "hiện lại chợ kỹ năng")); assertTrue(TrangApp.bo.an.isEmpty())
        assertNotNull(TrangApp.lenh(c, "thêm trang")); assertEquals(4, TrangApp.bo.trang.size)
        assertNotNull(TrangApp.lenh(c, "bớt trang 4")); assertEquals(3, TrangApp.bo.trang.size)
        assertNotNull(TrangApp.lenh(c, "Chuyển sang chế độ đơn giản")); assertTrue(CheDo.donGian)
        assertNotNull(TrangApp.lenh(c, "chế độ đầy đủ")); assertFalse(CheDo.donGian)
    }
    @Test fun cauThuongKhongBiHieuNham() {
        listOf("ăn sáng món gì", "ẩn dụ là gì", "gom tiền mua xe", "chuyển câu này sang tiếng Anh", "gộp hai tệp này", "hiện nay giá vàng bao nhiêu", "thêm trang sức vào danh sách", "xoá trang cuối của tệp")
            .forEach { assertNull(it, TrangApp.lenh(c, it)) }
        assertEquals(BoTrang.MAC_DINH, TrangApp.bo)
    }

    @Test fun taoTrangCoTenVaDoiTen() {
        val c = ApplicationProvider.getApplicationContext<Application>(); val n = TrangApp.run { nap(c); bo.trang.size }
        assertNotNull(TrangApp.lenh(c, "Tạo trang mới tên Giải trí")); assertEquals(n + 1, TrangApp.bo.trang.size); assertEquals("Giải trí", TrangApp.bo.trang.last().ten)
        assertNotNull(TrangApp.lenh(c, "đổi tên trang ${n + 1} thành Học tập")); assertEquals("Học tập", TrangApp.bo.trang.last().ten)
        listOf("tạo trang web tên Phòng khám", "tạo trang giới thiệu phòng khám").forEach { assertNull(it, TrangApp.lenh(c, it)) }
        assertNotNull(TrangApp.lenh(c, "bớt trang ${n + 1}"))
    }
}
