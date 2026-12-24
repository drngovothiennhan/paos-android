package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.drtamphuc.aiteam.os.ui.Mode
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.ui.KieuNen
import com.drtamphuc.aiteam.os.ui.Look
import com.drtamphuc.aiteam.os.ui.NenTroi
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.Skin
import com.drtamphuc.aiteam.os.ui.TrangKinh
import com.drtamphuc.aiteam.os.ui.Troi
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Trên nền trời, thẻ là kính nhưng thực đơn và hộp thoại nổi phải đặc để không lẫn chữ phía sau. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "vi-rVN-w392dp-h850dp-xhdpi")
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
class ThucDonNoiTest {
    @get:Rule val r = createComposeRule()
    private val c get() = RuntimeEnvironment.getApplication()
    @After fun don() { Look.pick(c, Skin.JADE); Look.pick(c, Mode.AUTO) }

    @Test fun thucDonDacTrenNenTroi() {
        Look.pick(c, Skin.TUOI_TRE); Look.pick(c, Mode.LIGHT); var cs: ColorScheme? = null; var kinh: androidx.compose.ui.graphics.Color? = null
        val canh = NenTroi.canh(KieuNen.TU_DONG, Troi.NANG, 14, 0xFF2F6BFF.toInt()); assertFalse(canh.phang)
        r.setContent { OsTheme { TrangKinh(canh) { cs = MaterialTheme.colorScheme; kinh = com.drtamphuc.aiteam.os.ui.LocalKinh.current; Column(Modifier.padding(24.dp)) { Text("Lịch học kế tiếp"); Box { Text("Mở"); DropdownMenu(true, {}) { DropdownMenuItem({ Text("Ẩn hôm nay") }, {}); DropdownMenuItem({ Text("Tắt thẻ Briefing") }, {}) } }; repeat(6) { Text("Chữ phía sau thực đơn dòng $it", style = MaterialTheme.typography.titleLarge) } } } } }
        r.waitForIdle(); for (m in listOf(cs!!.surface, cs!!.surfaceContainer, cs!!.surfaceContainerHigh)) assertEquals(1f, m.alpha); assertTrue("thẻ vẫn là kính", kinh!!.alpha < 1f)
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/anh/thuc-don.png")
        // Dải ngang giữa hai mục của thực đơn: chỉ có đúng một màu, không lẫn chữ hay nền phía sau.
        val a = android.graphics.BitmapFactory.decodeFile("build/anh/thuc-don.png"); val nen = a.getPixel(60, 372)
        for (y in 366..378) for (x in 50..250) { val p = a.getPixel(x, y); assertTrue("lộ chữ ở $x,$y", kotlin.math.abs(android.graphics.Color.red(p) - android.graphics.Color.red(nen)) < 6) }
    }
}
