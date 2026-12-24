package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.drtamphuc.aiteam.os.ui.LessonScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Điện thoại xoay ngang (800x360dp): mọi nút của màn Cuộc họp phải với tới được bằng cách cuộn. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w800dp-h360dp-land-xhdpi", application = android.app.Application::class)
class XoayNgangTest {
    @get:Rule(order = 0) val dongCsdl = object : org.junit.rules.ExternalResource() { override fun after() = com.drtamphuc.aiteam.os.data.OsDb.reset() }
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun cuocHopXoayNgangCuonToiNutBatDauVaChiGhiChu() {
        compose.setContent { OsTheme { LessonScreen() } }
        compose.onNodeWithText("Bắt đầu ghi").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Chỉ ghi chú, không ghi âm").performScrollTo().assertIsDisplayed()
    }
}
