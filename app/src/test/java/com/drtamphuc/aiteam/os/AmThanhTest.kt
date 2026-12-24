package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.lesson.LamSach
import com.drtamphuc.aiteam.os.record.DoMic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/** Ghi âm khi người nói nhỏ hoặc phòng ồn: lọc trước khi chép lời và cảnh báo ngay lúc ghi. */
class AmThanhTest {
    private val tan = LamSach.TAN_SO
    private fun rms(a: ShortArray, tu: Int = 0, den: Int = a.size): Double {
        var s = 0.0; for (i in tu until den) s += a[i].toDouble() * a[i]
        return sqrt(s / (den - tu).coerceAtLeast(1))
    }
    /** 2 giây ồn nền, 2 giây "giọng nói" (sóng 220 Hz có nhịp), 2 giây ồn nền. */
    private fun mau(giong: Int, on: Int): ShortArray {
        val rnd = java.util.Random(7)
        return ShortArray(tan * 6) { i ->
            val t = i.toDouble() / tan
            val nen = rnd.nextGaussian() * on
            val noi = if (i in tan * 2 until tan * 4) giong * sin(2 * PI * 220 * t) * (0.6 + 0.4 * sin(2 * PI * 3 * t)) else 0.0
            (nen + noi).toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    @Test fun nguoiNoiNhoDuocNangLenMucNgheRo() {
        val vao = mau(giong = 400, on = 12)
        val ra = LamSach.xuLy(vao)
        assertEquals(vao.size, ra.size)
        val truoc = rms(vao, tan * 2, tan * 4); val sau = rms(ra, tan * 2, tan * 4)
        assertTrue("trước=$truoc sau=$sau", sau > truoc * 5 && sau in 1500.0..6000.0)
    }

    @Test fun oNenGiuaCacCauDuocHaThap() {
        val vao = mau(giong = 400, on = 40)
        val ra = LamSach.xuLy(vao)
        val tiLeTruoc = rms(vao, 0, tan * 2 - 2000) / rms(vao, tan * 2, tan * 4)
        val tiLeSau = rms(ra, 0, tan * 2 - 2000) / rms(ra, tan * 2, tan * 4)
        assertTrue("trước=$tiLeTruoc sau=$tiLeSau", tiLeSau < tiLeTruoc * 0.6)
    }

    @Test fun tiengDaToKhongBiNoVaKhongTranBienDo() {
        val vao = mau(giong = 12000, on = 20)
        val ra = LamSach.xuLy(vao)
        assertTrue(ra.all { abs(it.toInt()) <= 32767 })
        assertTrue(rms(ra, tan * 2, tan * 4) < rms(vao, tan * 2, tan * 4) * 1.6)
    }

    @Test fun tiengRumThapBiLoc() {
        val rum = ShortArray(tan * 2) { (5000 * sin(2 * PI * 30 * it.toDouble() / tan)).toInt().toShort() }
        assertTrue(rms(LamSach.xuLy(rum), tan / 2, tan * 2) < rms(rum) * 0.3)
    }

    @Test fun tepRongHoacRatNganKhongHong() {
        assertEquals(0, LamSach.xuLy(ShortArray(0)).size)
        assertEquals(10, LamSach.xuLy(ShortArray(10) { 5 }).size)
    }

    private fun chay(d: DoMic, amp: (Int) -> Int, giay: Int): DoMic.Canh? {
        var kq: DoMic.Canh? = null
        for (i in 0 until giay * 8) kq = d.them(amp(i), i * 125L) ?: kq
        return kq
    }

    @Test fun canhBaoKhiTiengNhoKeoDai() {
        assertEquals(DoMic.Canh.NHO, chay(DoMic(), { 600 + (it % 5) * 80 }, 20))
        assertNull("mới 8 giây chưa đủ để kết luận", chay(DoMic(), { 600 }, 8))
    }

    @Test fun canhBaoKhiNenOnCaoLienTuc() {
        assertEquals(DoMic.Canh.ON, chay(DoMic(), { 5200 + (it % 7) * 900 }, 25))
    }

    @Test fun nguoiNoiBinhThuongCoNghiThiKhongCanhBao() {
        // Nói to xen kẽ nghỉ ngắn trong phòng yên: không nhỏ, không ồn.
        assertNull(chay(DoMic(), { if (it % 24 < 18) 9000 else 700 }, 40))
    }
}
