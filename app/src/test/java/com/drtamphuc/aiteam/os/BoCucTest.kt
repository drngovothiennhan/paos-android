package com.drtamphuc.aiteam.os

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drtamphuc.aiteam.os.ui.BoCuc
import com.drtamphuc.aiteam.os.ui.Skin
import com.drtamphuc.aiteam.os.ui.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", application = android.app.Application::class)
class BoCucTest {
    @get:Rule val compose = createComposeRule()

    @Test fun manRongGiuNguyen() { for (r in listOf(394, 412, 777, 1200)) assertEquals(1f, BoCuc.thu(r, 1.15f), 0.001f) }
    @Test fun manHepThuNheKhongQuaTamPhanTram() {
        val oppo = BoCuc.thu(351, 1.15f)
        assertTrue("$oppo", oppo in 0.92f..0.93f)
        for (r in listOf(280, 320, 340)) for (c in listOf(1f, 1.15f, 1.3f, 2f)) assertTrue(BoCuc.thu(r, c) in 0.92f..1f)
        assertEquals(1f, BoCuc.thu(0, 1f), 0f)
    }
    @Test fun chonCachCo() {
        assertEquals(BoCuc.Cach.NGUYEN, BoCuc.chon(90, 100, false).first)
        assertEquals(BoCuc.Cach.CO, BoCuc.chon(110, 100, false).first)
        assertEquals("co quá 12% thì chữ nhỏ khó đọc, để xuống dòng", BoCuc.Cach.NGUYEN, BoCuc.chon(120, 100, false).first)
        assertEquals("quá dài thì xuống dòng", BoCuc.Cach.NGUYEN, BoCuc.chon(200, 100, false).first)
        assertEquals("bắt buộc một hàng", BoCuc.Cach.CAT, BoCuc.chon(200, 100, true).first)
    }

    private fun cao(rong: Int, chu: String, maxLines: Int = Int.MAX_VALUE): Pair<Float, Float> {
        compose.setContent { Row { Text(chu, Modifier.testTag("o").width(rong.dp), fontSize = 16.sp, lineHeight = 24.sp, maxLines = maxLines); Text("A", Modifier.testTag("mau"), fontSize = 16.sp, lineHeight = 24.sp) } }
        fun h(t: String) = compose.onNodeWithTag(t).getUnclippedBoundsInRoot().let { it.bottom.value - it.top.value }
        return h("o") to h("mau")
    }
    @Test fun nhanDaiHonOMotItVanMotHang() { val (o, mau) = cao(105, "Buổi học và họp"); assertTrue("$o $mau", o <= mau + 1) }
    @Test fun doanVanVanXuongDong() { val (o, mau) = cao(140, "Các bạn nhớ nộp báo cáo thực hành Dược liệu trước 17 giờ thứ Sáu tuần này"); assertTrue("$o $mau", o > mau * 2) }
    @Test fun motDongKhongBaoGioThanhHai() { val (o, mau) = cao(60, "Tài liệu hướng dẫn thực hành", 1); assertTrue("$o $mau", o <= mau + 1) }
    @Test fun chuTrenNutHep() {
        compose.setContent { Row { Button({}, Modifier.width(150.dp)) { Text("Chọn ảnh có sẵn", Modifier.testTag("n")) }; Button({}) { Text("A", Modifier.testTag("m")) } } }
        val n = compose.onNodeWithTag("n", useUnmergedTree = true).getUnclippedBoundsInRoot(); val m = compose.onNodeWithTag("m", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$n $m", n.bottom - n.top <= m.bottom - m.top + 1.dp)
    }

    @Test fun giaoDienCuDuocChuyenChuKhongMat() {
        assertEquals(7, Skin.entries.size)
        assertEquals(Skin.TUOI_TRE, Skin.of("bien")); assertEquals(Skin.AITREND, Skin.of("tim")); assertEquals(Skin.LIQUID, Skin.of("spatial-3d")); assertEquals(Skin.JADE, Skin.of("ngoc"))
        assertEquals(null, Skin.of("khong-co")); assertEquals(null, Skin.of(null))
    }
}
