package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.drtamphuc.aiteam.os.congdong.CongDong
import com.drtamphuc.aiteam.os.ui.NoiHiuTmc
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class NoiHiuTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun thachDungChuanPkce() = // ví dụ chuẩn trong RFC 7636
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", CongDong.thach("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))

    @Test fun moiLanNoiMotKhoaVaKhoaKhongRaKhoiMay() {
        val a = CongDong.trangNoiHiu(app); val b = CongDong.trangNoiHiu(app)
        assertTrue(a, Regex("https://hiutmc\\.com/paos/#may=[A-Za-z0-9_-]{43}").matches(a))
        assertNotEquals(a, b)
    }

    @Test fun maLaKhongDoiDuoc() {
        val e = runCatching { CongDong.nhanTuHiu(app, "abcdefghijkl") }.exceptionOrNull()
        assertTrue(e?.message.orEmpty(), e?.message.orEmpty().contains("bấm nối HIU TMC"))
    }

    @Test fun thuKyThuatKhongHienRa() {
        assertEquals("", CongDong.Nguoi("231x@members.yhct-hiu.app", "Lan", false, "231x").thu)
        assertEquals("lan@gmail.com", CongDong.Nguoi("lan@gmail.com", "Lan", true).thu)
    }

    @Test fun chuaDangNhapThiChiCoMotNut() {
        compose.setContent { OsTheme { NoiHiuTmc(kiemMo = { true }) } }
        cho { compose.onAllNodes(androidx.compose.ui.test.hasText("Dùng tài khoản HIU TMC")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Dùng tài khoản HIU TMC").assertExists()
        compose.onNodeWithText("Ngắt nối HIU TMC").assertDoesNotExist()
        compose.onNodeWithText("Mở HIU TMC, đăng nhập sẵn").assertDoesNotExist()
    }

    @Test fun hiuChuaMoThiKhongHienNutDanToiTrangLoi() {
        compose.setContent { OsTheme { NoiHiuTmc(kiemMo = { false }) } }
        cho { compose.onAllNodes(androidx.compose.ui.test.hasText("MSSV", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Mở HIU TMC").assertExists()
        compose.onNodeWithText("Dùng tài khoản HIU TMC").assertDoesNotExist()
    }

    /** Việc kiểm mạng chạy luồng nền theo giờ thật. */
    private fun cho(dat: () -> Boolean) {
        val han = System.currentTimeMillis() + 15_000
        while (!dat() && System.currentTimeMillis() < han) { Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); compose.mainClock.advanceTimeBy(50) }
    }
}
