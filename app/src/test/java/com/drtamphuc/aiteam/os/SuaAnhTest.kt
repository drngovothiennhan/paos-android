package com.drtamphuc.aiteam.os

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.drtamphuc.aiteam.os.ngay.ChinhAnh
import com.drtamphuc.aiteam.os.ui.SuaAnhActivity
import org.junit.Assert.*
import org.junit.Test

class SuaAnhTest {
    private val W = 240; private val H = 180
    private fun c(r: Int, g: Int = r, b: Int = r) = (0xff shl 24) or (r shl 16) or (g shl 8) or b
    private fun s(p: Int) = ((p shr 16 and 255) + (p shr 8 and 255) + (p and 255)) / 3

    @Test fun xoaVatTraLaiNenVaKhongDungToiChoKhac() {
        // Nền kẻ sọc dọc, một ô đỏ nằm giữa.
        val nen = IntArray(W * H) { if (it % W / 8 % 2 == 0) c(200) else c(120) }
        val trong = { i: Int -> val x = i % W; val y = i / W; x in 100..130 && y in 70..100 }
        val anh = IntArray(nen.size) { if (trong(it)) c(230, 20, 20) else nen[it] }
        val ra = ChinhAnh.xoaVat(anh, W, H, BooleanArray(nen.size, trong))!!
        val lech = nen.indices.filter(trong).map { kotlin.math.abs(s(ra[it]) - s(nen[it])) }.average()
        assertTrue("sọc phải nối liền, lệch $lech", lech < 14)
        assertTrue(nen.indices.none { trong(it) && (ra[it] shr 16 and 255) - (ra[it] and 255) > 60 })
        nen.indices.forEach { val x = it % W; val y = it / W; if (x < 90 || x > 140 || y < 60 || y > 110) assertEquals(anh[it], ra[it]) }
    }

    @Test fun xoaVatBietTuChoiVaBietDung() {
        val a = IntArray(W * H) { c(100) }
        assertNull(ChinhAnh.xoaVat(a, W, H, BooleanArray(a.size) { it % 10 < 8 }))
        assertArrayEquals(a, ChinhAnh.xoaVat(a, W, H, BooleanArray(a.size)))
        assertNull(ChinhAnh.xoaVat(a, W, H, BooleanArray(a.size) { it % W in 50..80 && it / W in 50..80 }) { false })
        assertNotNull("vật sát góc ảnh", ChinhAnh.xoaVat(a, W, H, BooleanArray(a.size) { it % W < 20 && it / W < 20 }))
    }

    @Test fun lamDepSachGiayLamNet() {
        val toi = IntArray(W * H) { c(20 + it % W / 4) }
        assertTrue(ChinhAnh.tuDep(toi, W, H).map(::s).average() > toi.map(::s).average() * 1.3)
        // Giấy vàng, nửa dưới bị bóng che, có nét mực.
        val muc = { i: Int -> i % W % 40 in 10..13 && i / W % 30 in 5..20 }
        val giay = IntArray(W * H) { val k = if (it / W > H / 2) .5 else 1.0; if (muc(it)) c((40 * k).toInt()) else c((220 * k).toInt(), (205 * k).toInt(), (170 * k).toInt()) }
        val sach = ChinhAnh.taiLieu(giay, W, H)
        assertTrue(sach.indices.filter { !muc(it) }.map { s(sach[it]) }.average() > 245); assertTrue(sach.indices.filter(muc).map { s(sach[it]) }.average() < 40)
        val phang = IntArray(W * H) { c(128) }; assertArrayEquals(phang, ChinhAnh.lamNet(phang, W, H))
    }

    @Test fun moNenGiuNguyenNguoi() {
        val a = IntArray(W * H) { if ((it % W / 2 + it / W / 2) % 2 == 0) c(250) else c(10) }
        val m = FloatArray(a.size) { if (it % W in 80..160) 1f else 0f }
        val ra = ChinhAnh.moNen(a, W, H, m); val i = 90 * W + 120; val j = 90 * W + 20
        assertEquals(a[i], ra[i]); assertTrue(s(ra[j]) in 90..170)
        val t = ChinhAnh.tachNen(a, m); assertEquals(255, t[i] ushr 24); assertEquals(0, t[j] ushr 24)
    }

    @Test fun cheKinVaTimDungThuCanChe() {
        val a = IntArray(W * H) { if (it % 2 == 0) c(255) else c(0) }
        val ra = ChinhAnh.che(a, W, H, 20, 20, 120, 50); assertTrue(ra[30 * W + 40] == ra[30 * W + 41]); assertEquals(a[0], ra[0])
        listOf("Liên hệ: 0912 345 678", "gmail: sv.yhct@hiu.edu.vn", "STK 1903 5678 9012 34", "+84 912345678", "CCCD 079201001234").forEach { assertTrue(it, ChinhAnh.nenChe(it)) }
        listOf("Bài 5: Bát cương", "Ngày 23/12/2026 lúc 13:00", "Tổng 185.000đ", "Phòng 304, tầng 3").forEach { assertFalse(it, ChinhAnh.nenChe(it)) }
    }

    @Test fun khungCatVaGoc() {
        val (w, h) = ChinhAnh.khungSauXoay(1000, 600, 10f); assertEquals(1000 / 600f, w / h.toFloat(), .02f); assertTrue(w in 700..950)
        assertEquals(1000 to 600, ChinhAnh.khungSauXoay(1000, 600, 0f))
        assertEquals(3.1f, ChinhAnh.gocChu(listOf(3f, 3.1f, 3.2f, 88f))!!, .11f); assertNull(ChinhAnh.gocChu(listOf(90f, 91f))); assertNull(ChinhAnh.gocChu(emptyList()))
        val r = SuaAnhActivity.khungTiLe(1000, 500, 1f); assertEquals(1f, r.width * 1000 / (r.height * 500), .01f)
        assertEquals(Rect(0f, 0f, .5f, 1f), SuaAnhActivity.keoCat(Rect(0f, 0f, 1f, 1f), 3, -.5f, 0f)); assertEquals(Rect(.5f, .5f, 1f, 1f), SuaAnhActivity.keoCat(Rect(0f, 0f, .5f, .5f), 4, 2f, 2f))
        assertTrue(SuaAnhActivity.keoCat(Rect(0f, 0f, 1f, 1f), 0, 5f, 5f).width >= .079f)
        val vong = (0..40).map { Offset(200 + 100 * kotlin.math.cos(it / 40.0 * 6.28).toFloat(), 200 + 100 * kotlin.math.sin(it / 40.0 * 6.28).toFloat()) }
        assertTrue(SuaAnhActivity.khepVong(vong, 20f)); assertFalse(SuaAnhActivity.khepVong((0..40).map { Offset(it * 10f, 5f) }, 20f))
    }
}
