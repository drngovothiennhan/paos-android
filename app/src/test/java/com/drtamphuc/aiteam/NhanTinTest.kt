package com.drtamphuc.aiteam

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NhanTinTest {
    private class Gia : NhanTin.May {
        var gio = 1_800_000_000_000L; var phien = true; var sang = true; var mocTin = 10L
        var tra: (String) -> JSONObject = { cho(25_000); JSONObject("""{"last":$mocTin,"items":[]}""") }
        val hoi = ArrayList<String>(); val hien = ArrayList<Long>(); var duyet = 0; var giu = 0L; var ve = 0; var hienHong = -1L
        fun cho(ms: Long) { gio += ms }
        override fun bayGio() = gio
        override fun coPhien() = phien
        override fun manSang() = sang
        override fun moc() = mocTin
        override fun luuMoc(v: Long) { mocTin = v }
        override fun hoi(duong: String, choMs: Int): JSONObject { hoi += duong; return if ("cong/ds" in duong) JSONObject("{}") else tra(duong) }
        override fun hien(tin: JSONObject) { if (tin.getLong("id") == hienHong) error("hỏng"); hien += tin.getLong("id") }
        override fun duyet(ds: JSONObject) { duyet++ }
        override fun giuThuc(ms: Long) { giu += ms }
        override fun veWidget() { ve++ }
        override fun ghiOk(luc: Long) {}
    }

    @Test fun lanDauChiGhiMoc() {
        val g = Gia().apply { mocTin = -1; tra = { JSONObject("""{"last":77,"items":[{"id":77}]}""") } }
        NhanTin(g).motVong(); assertEquals(77L, g.mocTin); assertTrue(g.hien.isEmpty())
    }

    @Test fun tinHongKhongChanTinSau() {
        val g = Gia().apply { hienHong = 12; tra = { JSONObject("""{"last":13,"items":[{"id":11},{"id":12},{"id":13}]}""") } }
        assertEquals(0L, NhanTin(g).motVong()); assertEquals(listOf(11L, 13L), g.hien); assertEquals(13L, g.mocTin)
    }

    @Test fun tinQuaSauGioKhongDonRaManHinh() {
        val g = Gia(); g.tra = { JSONObject("""{"last":12,"items":[{"id":11,"t":${g.gio - 7 * 3600_000L}},{"id":12,"t":${g.gio}}]}""") }
        NhanTin(g).motVong(); assertEquals(listOf(12L), g.hien)
    }

    /** Lỗi gốc: máy thức cả ngày. Một giờ tắt màn hình không có tin thì tổng thời gian giữ thức phải rất nhỏ. */
    @Test fun motGioTatManKhongGiuMayThuc() {
        val g = Gia().apply { sang = false }; val n = NhanTin(g); val dau = g.gio
        while (g.gio - dau < 3600_000L) g.cho(n.motVong())
        assertTrue("giữ ${g.giu} ms", g.giu < 3600_000L * 8 / 100)
        assertTrue("hỏi ${g.hoi.size} lần", g.hoi.size < 240); assertEquals(0, g.ve)
    }

    @Test fun mayChuTraNgayKhongQuayVong() {
        val g = Gia().apply { tra = { JSONObject("""{"last":10,"items":[]}""") } }
        assertTrue(NhanTin(g).motVong() >= 5_000)
    }

    @Test fun matMangLuiDanRoiHoiLaiNgay() {
        val g = Gia().apply { tra = { error("mất mạng") } }; val n = NhanTin(g)
        val cho = (1..8).map { n.motVong() }
        assertEquals(1_500L, cho[0]); assertEquals(15_000L, cho.last()); assertEquals(cho.sorted(), cho)
        g.sang = false; assertEquals(60_000L, n.motVong())
        n.batDauLai(); assertEquals(1_500L, n.motVong())
    }

    @Test fun viecChoDuyetDiKemVongTin() {
        val g = Gia(); val n = NhanTin(g); n.motVong(); n.motVong(); assertEquals(2, g.duyet)
        g.phien = false; val c = g.hoi.size; assertEquals(NhanTin.CHUA_DANG_NHAP_MS, n.motVong()); assertEquals(c, g.hoi.size)
    }
}
