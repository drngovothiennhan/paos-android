package com.drtamphuc.aiteam.os

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.note.*
import com.drtamphuc.aiteam.os.ui.*
import com.drtamphuc.aiteam.os.ui.note.SoanGhi
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Bốn chỗ sếp báo ở 2.51.3: chữ trên dòng kẻ, ghi chú trong cuộc họp, cỡ chữ, biểu tượng. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "vi-rVN-w392dp-h850dp-xhdpi")
class AnhDot2514Test {
    @get:Rule val man = createComposeRule()
    private val c get() = RuntimeEnvironment.getApplication()
    @After fun don() { Look.pick(c, TextSize.NORMAL); com.drtamphuc.aiteam.os.data.OsDb.reset() }
    private fun chup(t: String) { man.waitForIdle(); man.onRoot().captureRoboImage("build/anh/$t.png") }
    private val chu = "Ngoại cơ sở II – Thoát vị bẹn\nĐịnh nghĩa: tạng trong ổ bụng chui qua điểm yếu của thành bụng, gặp nhiều ở nam giới.\n- Khám khi đứng và khi nằm\n- Nghiệm pháp chạm ngón\n- **Biến chứng:** nghẹt, thủng\n1. Hỏi bệnh\n2. Khám bụng\nDòng cuối vẫn phải nằm trên dòng kẻ, không trôi xuống dưới."

    private fun goTrenGiay(ten: String, g: MauGiay) {
        val (co, dong) = KhoGhi.coMay(c); val s = SoGhi(null, voTan = true); s.coChu = co; s.dongKe = dong; s.trang[0] = s.trang[0].copy(giay = g, dong = dong); s.cc = CongCu.CHU
        val kn = KhungNhin(); man.setContent { OsTheme { SoanGhi(s, kn, KhoAnh(null) { null }, Modifier.fillMaxSize()) } }
        man.onNodeWithContentDescription("Trang ghi chú").performTouchInput { down(Offset(60f, 130f)); up() }
        man.onNodeWithContentDescription("Ô gõ chữ").performTextInput(chu); chup("$ten-dang-go")
        val o = man.onNodeWithContentDescription("Ô gõ chữ").fetchSemanticsNode(); val l = mutableListOf<androidx.compose.ui.text.TextLayoutResult>().also { o.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!(it) }[0]
        val h = s.trang[0].vat[0] as HopChu; val ti = o.boundsInRoot.height / l.size.height; val n = l.lineCount - 1
        org.junit.Assert.assertEquals("hàng cuối khi đang gõ trôi khỏi dòng kẻ", n * h.hang * kn.k, (l.lastBaseline - l.firstBaseline) * ti, 2.5f)
        man.onNodeWithContentDescription("Bút").performClick(); chup("$ten-xong")
    }
    @Test fun goGiayKe() = goTrenGiay("ke", MauGiay.KE)
    @Test fun goKeRong() = goTrenGiay("ke-rong", MauGiay.KE_RONG)
    @Test fun goCoChuLon() { Look.pick(c, TextSize.XLARGE); goTrenGiay("ke-chu-lon", MauGiay.KE) }

    private fun khung(ten: String, dangO: Screen, than: @androidx.compose.runtime.Composable () -> Unit) {
        man.setContent { OsTheme { Surface(color = MaterialTheme.colorScheme.background) { Column { Box(Modifier.weight(1f)) { than() }; Surface { ThanhDuoi(DockLayout.tabs(c, false), { it == dangO }, MaterialTheme.colorScheme.primary.copy(alpha = .13f)) {} } } } } }
        chup(ten)
    }
    @Test fun manThem() = khung("them", Screen.APPS) { AppsScreen {} }
    @Test fun manThemChuLon() { Look.pick(c, TextSize.XLARGE); khung("them-chu-lon", Screen.APPS) { AppsScreen {} } }
    @Test @Config(qualifiers = "vi-rVN-w360dp-h780dp-xhdpi") fun manThemHep() { Look.pick(c, TextSize.LARGE); khung("them-hep", Screen.APPS) { AppsScreen {} } }
    @Test @Config(qualifiers = "vi-rVN-w1280dp-h800dp-land-xhdpi") fun manThemMayTinhBang() = khung("them-bang", Screen.APPS) { AppsScreen {} }

    private fun buoi(ten: String, m: LessonStore.Meta) {
        LessonStore.save(c, m); LessonStore.nho(c, "tab_" + m.token, 2); LessonStore.nhoChu(c, "xem", m.token)
        man.setContent { OsTheme { Surface { LessonScreen() } } }; man.waitForIdle()
        if (m.pdfFile == null) man.onNodeWithText("Viết ghi chú cho buổi này").performClick()
        man.waitUntil(8000) { man.onAllNodesWithContentDescription("Trang ghi chú").fetchSemanticsNodes().isNotEmpty() }
        man.onNodeWithContentDescription("Bút").assertIsDisplayed(); man.onNodeWithContentDescription("Dạ quang").assertIsDisplayed(); chup(ten)
        assertTrue(LessonStore.get(c, m.token)!!.pdfFile != null)
    }
    @Test fun buoiDaLuuKhongPdfVanCoGhiChu() = buoi("buoi-da-luu", LessonStore.Meta("b1", "Ngoại cơ sở II", 1000L, null, emptyList(), "", ketThuc = true))
    @Test @Config(qualifiers = "vi-rVN-w1280dp-h800dp-land-xhdpi") fun buoiMayTinhBang() = buoi("buoi-bang", LessonStore.Meta("b2", "Ngoại cơ sở II", 1000L, null, emptyList(), "", ketThuc = true))
    @Test fun manThemThuong() { khung("trang-chu", Screen.HOME) { HomeScreen(com.drtamphuc.aiteam.os.data.Repository(c)) {} } }
    @Test fun trangChuChuLon() { Look.pick(c, TextSize.XLARGE); khung("trang-chu-lon", Screen.HOME) { HomeScreen(com.drtamphuc.aiteam.os.data.Repository(c)) {} } }
    private fun trangThaiGhi(v: Any?) { val q = com.drtamphuc.aiteam.os.record.RecorderService::class.java.getDeclaredField("mutable").apply { isAccessible = true }.get(null); (q as kotlinx.coroutines.flow.MutableStateFlow<Any?>).value = v }
    @Test fun dangGhiAmCoTrinhVietMoi() {
        val ten = "b3-giay-1.pdf"; GiayTrang.tao(LessonStore.pdf(c, ten), 1, GiayTrang.Kieu.KE); LessonStore.save(c, LessonStore.Meta("b3", "Ngoại cơ sở II", System.currentTimeMillis(), ten, emptyList(), "")); LessonStore.datDangHoc(c, "b3")
        trangThaiGhi(com.drtamphuc.aiteam.os.record.RecorderService.State(0L, emptyList()))
        man.mainClock.autoAdvance = false
        try {
            man.setContent { OsTheme { Surface { LessonScreen() } } }; repeat(20) { man.mainClock.advanceTimeBy(100) }
            man.onNodeWithContentDescription("Bút").assertIsDisplayed(); man.onNodeWithContentDescription("Trang ghi chú").assertIsDisplayed(); man.onAllNodesWithText("Ghi chú của bạn", substring = true).assertCountEquals(0)
            man.onRoot().captureRoboImage("build/anh/buoi-dang-ghi.png")
        } finally { trangThaiGhi(null); LessonStore.datDangHoc(c, null) }
    }
    @Test fun chuanBi() { man.setContent { OsTheme { Surface { LessonScreen() } } }; chup("buoi-chuan-bi") }
}
