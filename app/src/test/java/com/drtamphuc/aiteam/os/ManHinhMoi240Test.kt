package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.HiuTmcScreen
import com.drtamphuc.aiteam.os.ui.OnboardingGate
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class ManHinhMoi240Test {
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun lichTruongChiXinQuyenLich() {
        compose.setContent { OsTheme { Surface { HiuTmcScreen(Repository(ctx)) {} } } }
        compose.onNodeWithText("Dùng Google Lịch").assertIsDisplayed()
        compose.onNodeWithText("Lấy từ ảnh chụp lịch").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/anh/hiu-chua-quyen.png")
        compose.onNodeWithText("Cách khác").performClick()
        compose.onNodeWithText("Lấy từ ảnh chụp lịch").assertIsDisplayed()
    }

    @Test fun coQuyenMaChuaThayBuoiHoc() {
        Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.READ_CALENDAR)
        compose.setContent { OsTheme { Surface { HiuTmcScreen(Repository(ctx)) {} } } }
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithText("Kiểm tra lại").assertExists() }.isSuccess }
        compose.onRoot().captureRoboImage("build/anh/hiu-chua-thay.png")
    }

    @Test fun trangChaoDungNgay() {
        compose.setContent { OsTheme { Surface { OnboardingGate {} } } }
        compose.waitForIdle()
        compose.onNodeWithText("Tiếp tục với Google").assertExists()
        compose.onNode(androidx.compose.ui.test.isDialog()).captureRoboImage("build/anh/trang-chao.png")
        compose.onNodeWithText("Dùng ngay").performClick()
        compose.onNodeWithText("Tiếp tục với Google").assertDoesNotExist()
    }
}
