package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.drtamphuc.aiteam.os.ui.CAC_MUC_CONG_DONG
import com.drtamphuc.aiteam.os.ui.ChoKyNangScreen
import com.drtamphuc.aiteam.os.ui.CongDong
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class CongDongTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tabCongDongHienDuNamMucVaQuyTac() {
        compose.setContent { OsTheme { ChoKyNangScreen() } }
        compose.onNodeWithText("Cộng đồng").performClick()
        CAC_MUC_CONG_DONG.forEach { compose.onNodeWithText(it.ten).assertExists() }
        compose.onNodeWithText("Nội dung y khoa trong cộng đồng chỉ để học tập", substring = true).assertExists()
    }

    @Test fun lienKetTroVeKhoCongDongVaDungHttps() {
        assertEquals(5, CAC_MUC_CONG_DONG.size)
        CAC_MUC_CONG_DONG.forEach {
            assertTrue(it.duoi.startsWith("/"))
            assertTrue(CongDong.lienKet(it.duoi).startsWith("https://github.com/"))
        }
    }
}
