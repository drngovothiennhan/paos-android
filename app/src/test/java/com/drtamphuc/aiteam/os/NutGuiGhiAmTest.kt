package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import com.drtamphuc.aiteam.os.ui.NutGuiGhiAm
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Một nút cho gửi và nói: chạm gửi khi có chữ, giữ 3 giây thì ghi âm, chưa có chữ thì chạm là ghi âm. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class NutGuiGhiAmTest {
    @get:Rule val compose = createComposeRule()
    private var gui = 0
    private var ghi = 0

    private fun dat(coChu: Boolean, nghe: Boolean = false, cho: Boolean = false) {
        compose.setContent { OsTheme { NutGuiGhiAm(coChu, nghe, cho, { gui++ }, { ghi++ }) } }
    }

    @Test fun coChuChamLaGui() {
        dat(true)
        compose.onNodeWithContentDescription("Gửi", substring = true).performClick()
        assertEquals(1 to 0, gui to ghi)
    }

    @Test fun chuaCoChuChamLaGhiAm() {
        dat(false)
        compose.onNodeWithContentDescription("Nói với PAOS").performClick()
        assertEquals(0 to 1, gui to ghi)
    }

    @Test fun dangNgheChamLaDung() {
        dat(true, nghe = true)
        compose.onNodeWithContentDescription("Dừng nghe").performClick()
        assertEquals(0 to 1, gui to ghi)
    }

    @Test fun dangGuiThiKhongGuiTrung() {
        dat(true, cho = true)
        compose.onNodeWithContentDescription("Gửi", substring = true).performClick()
        assertEquals(0 to 0, gui to ghi)
    }

    @Test fun giuBaGiayThiGhiAmKhongGui() {
        dat(true)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Gửi", substring = true).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(2_500)
        assertEquals(0 to 0, gui to ghi)
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithContentDescription("Gửi", substring = true).performTouchInput { up() }
        compose.mainClock.advanceTimeBy(100)
        assertEquals(0 to 1, gui to ghi)
    }
}
