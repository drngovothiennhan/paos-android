package com.drtamphuc.aiteam.os

import android.app.Application
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.ui.DayLineHero
import com.drtamphuc.aiteam.os.ui.KieuNen
import com.drtamphuc.aiteam.os.ui.NenTroi
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.Troi
import com.drtamphuc.aiteam.os.widget.NenKinhWidget
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Trời đêm có trăng: trăng nằm ô riêng, không bị chữ đè (thẻ Trang chủ và widget). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class TroiDemShotTest {
    @get:Rule val compose = createComposeRule()
    private val dem = NenTroi.canh(KieuNen.TU_DONG, Troi.MAY, 19)

    @Test fun theTrangChu() {
        compose.setContent {
            OsTheme {
                Box(Modifier.padding(12.dp)) {
                    DayLineHero(
                        "Thứ Hai", "14 tháng 12", "Mùng 6 tháng Mười Một, năm Bính Ngọ · Tiết Đại tuyết", "Buổi tối an lành, sếp",
                        "Chưa có việc gấp. Sếp cần gì cứ nói với PAOS. Trời 27°C, có mây.", emptyList(), 0, 0, true, false,
                        robot = {}, onBell = {}, onSettings = {}, canh = dem,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/anh/the-trang-chu-dem.png")
    }

    /** Chữ hệ thống to (OPPO của sếp 1,15; tới 1,3): đồng hồ, ngày, thời tiết vẫn thẳng một hàng. */
    @Test fun theTrangChuChuTo() {
        compose.setContent {
            OsTheme {
                androidx.compose.foundation.layout.Column(Modifier.padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    listOf(1f, 1.15f, 1.3f).forEach { co ->
                        val m = androidx.compose.ui.platform.LocalDensity.current
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(m.density, co)) {
                            DayLineHero(
                                "Thứ Tư", "23 tháng 12", "15 tháng Mười Một, năm Bính Ngọ · Tiết Đông chí", "Chào buổi tối, sếp Nhân",
                                "Bạn cần gì cứ nói với em.", emptyList(), 0, 0, true, false,
                                robot = { Box(Modifier.padding(23.dp)) }, onBell = {}, onSettings = {}, canh = dem, weather = if (co == 1.3f) "" else "28°C, có mây", lichCaNgay = 2,
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/anh/the-trang-chu-chu-to.png")
    }

    @Test fun widgetDem() {
        val a = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val host = FrameLayout(a).apply { setBackgroundColor(0xFF444444.toInt()); setPadding(24, 24, 24, 24) }
        val v = a.layoutInflater.inflate(R.layout.os_widget, host, false)
        val d = a.resources.displayMetrics.density
        v.findViewById<ImageView>(R.id.os_nen).setImageBitmap(NenKinhWidget.nen(dem, (340 * d).toInt(), (300 * d).toInt(), d))
        val mat = NenKinhWidget.mat(dem, a)
        assertNotNull(mat)
        v.findViewById<ImageView>(R.id.os_mat).apply { visibility = View.VISIBLE; setImageBitmap(mat) }
        v.findViewById<TextView>(R.id.os_title).text = "Chào buổi tối"
        v.findViewById<TextView>(R.id.os_sub).text = "Thứ Hai 14/12 · 19:06"
        host.addView(v, FrameLayout.LayoutParams((340 * d).toInt(), (300 * d).toInt()))
        a.setContentView(host)
        host.captureRoboImage("build/anh/widget-dem.png")
    }
}
