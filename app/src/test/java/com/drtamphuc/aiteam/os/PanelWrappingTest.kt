package com.drtamphuc.aiteam.os

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.onRoot
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.CenterScreen
import com.drtamphuc.aiteam.os.ui.MemoryScreen
import com.drtamphuc.aiteam.os.ui.OfficeScreen
import org.junit.After
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.drtamphuc.aiteam.os.ui.LocalMauMan
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.Panel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w360dp-h880dp-xhdpi", application = android.app.Application::class)
class PanelWrappingTest {
    @get:Rule val compose = createComposeRule()

    @After fun closeDb() = com.drtamphuc.aiteam.os.data.OsDb.reset()

    @Test fun triNhoBamDuocTabCuoi() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        compose.setContent {
            OsTheme {
                CompositionLocalProvider(LocalMauMan provides Color.Blue) {
                    Box(Modifier.width(300.dp)) { com.drtamphuc.aiteam.os.ui.NhoAiTeam(Repository(app)) }
                }
            }
        }
        val last = compose.onNode(hasText("Đã duyệt (", substring = true))
        last.performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onRoot().captureRoboImage("build/anh/tri-nho-man-hep.png")
    }

    @Test fun haTangHienDuBaNut() {
        compose.setContent {
            OsTheme {
                CompositionLocalProvider(LocalMauMan provides Color.Blue) {
                    Box(Modifier.width(300.dp)) { CenterScreen {} }
                }
            }
        }
        compose.onNodeWithText("Bật bóng nổi").assertIsDisplayed()
        compose.onNodeWithText("Điều khiển máy").assertIsDisplayed()
        compose.onNodeWithText("Mở bản web").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/anh/ha-tang-man-hep.png")
    }

    @Test fun vanPhongMoRongHienLuaChonCuoi() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        app.getSharedPreferences("van_phong", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        compose.setContent {
            OsTheme {
                CompositionLocalProvider(LocalMauMan provides Color.Blue) {
                    Box(Modifier.width(300.dp)) { OfficeScreen() }
                }
            }
        }
        // 2.33.2: màn hẹp vẫn thấy đủ nút tạo tài liệu và bộ lọc Trên máy / Máy chủ, bấm được.
        compose.onNodeWithText("+ Word").assertIsDisplayed()
        compose.onNodeWithText("Máy chủ").assertIsDisplayed().performClick()
        compose.onNodeWithText("Trên máy", substring = true).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/anh/van-phong-man-hep.png")
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test fun hangCuoiNamTrongTheVaBamDuoc() {
        var clicked = false
        compose.setContent {
            OsTheme {
                CompositionLocalProvider(LocalMauMan provides Color.Blue) {
                    Box(Modifier.width(300.dp).height(400.dp)) {
                        LazyColumn {
                            item {
                                Panel(Modifier.testTag("panel")) {
                                    Text("Mẫu giao việc nhanh")
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Phân tích tệp", "Soạn văn bản", "Lịch công tác").forEach { name ->
                                            OutlinedButton({ clicked = true }, Modifier.width(184.dp)) { Text(name) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val last = compose.onNodeWithText("Lịch công tác")
        val panel = compose.onNodeWithTag("panel")
        assertTrue(last.getUnclippedBoundsInRoot().bottom < panel.getUnclippedBoundsInRoot().bottom)
        last.performClick()
        assertTrue(clicked)
    }
}
