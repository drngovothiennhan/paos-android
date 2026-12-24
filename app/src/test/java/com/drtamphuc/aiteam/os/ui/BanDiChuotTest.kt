package com.drtamphuc.aiteam.os.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 23/12: màn Xem máy tính bấm vào chữ nhỏ hay lệch, nên có bàn di chuột: rê, bấm, giữ, cuộn, kéo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w392dp-h850dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BanDiChuotTest {
    @get:Rule val man = createComposeRule()
    private val bam = mutableListOf<String>(); private val cuon = mutableListOf<Int>(); private var tro = Offset.Zero; private val keo = mutableListOf<Offset>()
    private fun dung(k: Boolean = false) = man.setContent { Box(Modifier.fillMaxSize()) { BanDiChuot(Modifier.fillMaxSize(), k, { tro += it }, { bam += it }, { cuon += it }, { tro }) { keo += it } } }
    private fun ban() = man.onNodeWithContentDescription("Bàn di chuột")

    @Test fun chamLaBamGiuLaChuotPhai() {
        dung(); ban().performTouchInput { click() }; man.waitForIdle(); assertEquals(listOf("click"), bam); assertEquals(Offset.Zero, tro)
        ban().performTouchInput { longClick(durationMillis = 900) }; man.waitForIdle(); assertEquals(listOf("click", "rclick"), bam)
    }
    @Test fun reKhongBam() {
        dung(); ban().performTouchInput { swipe(center, center + Offset(200f, 80f), 300) }; man.waitForIdle()
        assertTrue(bam.isEmpty()); assertTrue("$tro", tro.x > 120f && tro.y > 40f)
    }
    @Test fun haiNgonLaCuon() {
        dung(); ban().performTouchInput { down(0, center); down(1, center + Offset(120f, 0f)); repeat(6) { moveBy(0, Offset(0f, 40f)); moveBy(1, Offset(0f, 40f)) }; up(0); up(1) }; man.waitForIdle()
        assertTrue("$cuon", cuon.size >= 3 && cuon.all { it > 0 }); assertTrue(bam.isEmpty()); assertEquals(Offset.Zero, tro)
    }
    @Test fun keoTuChoDatNgon() {
        dung(true); ban().performTouchInput { swipe(center, center + Offset(150f, 0f), 300) }; man.waitForIdle()
        assertEquals(listOf(Offset.Zero), keo); assertTrue(bam.isEmpty())
    }
    @Test fun chupMan() {
        man.setContent { OsTheme { PcRemoteScreen() } }; man.waitForIdle(); ban().assertExists(); man.onRoot().captureRoboImage("build/anh/xem-may-tinh.png")
    }
}
