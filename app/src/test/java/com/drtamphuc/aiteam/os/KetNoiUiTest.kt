package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.ToolsScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w360dp-h800dp-xhdpi", application = Application::class)
class KetNoiUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun taiKhoanLichVaUngDungNgoaiCoVaiTroRieng() {
        var den: Screen? = null
        compose.setContent { OsTheme { Surface { ToolsScreen { den = it } } } }
        compose.onNodeWithText("Kết nối của tôi").assertIsDisplayed()
        compose.onNodeWithText("Chưa đăng nhập").assertIsDisplayed()
        compose.onNodeWithText("Đăng nhập PAOS").performClick()
        assertEquals(Screen.ACCOUNT, den)
        compose.onRoot().captureRoboImage("build/anh/ket-noi-cua-toi.png")

        fun cuonToi(chu: String) = compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(chu))
        cuonToi("Cho đọc lịch")
        compose.onNodeWithText("Cho đọc lịch").assertIsDisplayed()
        cuonToi("Tiếp tục với Google")
        compose.onNodeWithText("Tiếp tục với Google").assertIsDisplayed()
        cuonToi("Nâng cao")
        compose.onNodeWithText("Nâng cao").performClick()
        cuonToi("Quản lý khóa AI")
        compose.onNodeWithText("Quản lý khóa AI").performClick()
        assertEquals(Screen.GUIDE_API, den)
    }
}
