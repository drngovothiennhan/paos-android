package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.note.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Chân của MỌI hàng chữ gõ phải nằm ngay trên một dòng kẻ, ở mọi mẫu giấy, mọi cỡ chữ. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class DongKeTest {
    private val dai = (1..40).joinToString("\n") { "Dòng $it: Ngoại cơ sở II, thoát vị bẹn, chữ dài cho xuống hàng thêm một lần nữa nhé" }
    private fun lech(t: Trang, h: HopChu): Float {
        val (b, g) = t.ke(h.y)!!; val l = VeTrang.boChu(h)
        return (0 until l.lineCount).maxOf { i -> val chan = h.y + l.getLineBaseline(i) + VeTrang.hoChan(h); val d = (chan - g) / b; Math.abs(d - Math.round(d)) * b }
    }
    @Test fun moiHangNamTrenDongKe() {
        for (g in MauGiay.entries) for (co in listOf(20f, 32f, 46f, 60f, 76f)) for (y in listOf(5f, 48f, 333f, 701f)) for (dong in listOf(48f, 70f, 114f)) {
            val t = Trang("t", giay = g, dong = dong); if (t.ke() == null) continue
            val h = t.nan(HopChu("a", 56f, y, 888f, dai, -1, co)); assertTrue("$g $co $y lệch ${lech(t, h)}", lech(t, h) < 0.6f)
        }
    }
    @Test fun dinhDangVaDanhSachVanDungHang() {
        val t = Trang("t", giay = MauGiay.KE); val h = t.nan(HopChu("a", 56f, 48f, 888f, "# Đề mục\n- ý một\n- **ý hai** đậm\n\n1. số một\n- [ ] việc", -1, 32f)); assertTrue(lech(t, h) < 0.6f)
    }
    @Test fun goKeoDoiGiayDeuBamLai() {
        val s = SoGhi(null, macDinh = MauGiay.KE); s.ghiChu(0, HopChu("a", 56f, 71f, 800f, dai, -1, 32f)); fun h() = s.trang[0].vat.first { it.id == "a" } as HopChu
        assertTrue(h().hang > 0f && lech(s.trang[0], h()) < 0.6f)
        s.datGiay(0, MauGiay.KE_RONG, s.trang[0].nen, false); assertTrue(h().hang > 0f && lech(s.trang[0], h()) < 0.6f)
        s.datGiay(0, MauGiay.TRON, s.trang[0].nen, false); assertEquals(0f, h().hang, 0f)
    }
    @Test @Config(qualifiers = "w392dp-h850dp-xhdpi") fun chuGhiChuDocDuocTrenDienThoai() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val (co, dong) = KhoGhi.coMay(c); val dp = co * 392 / RONG; assertTrue("$dp dp", dp >= 17f); assertTrue(dong >= co * 1.4f)
    }
}
