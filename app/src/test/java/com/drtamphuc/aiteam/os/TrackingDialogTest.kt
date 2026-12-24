package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import com.drtamphuc.aiteam.os.ui.FollowUp
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.TrackingDialog
import com.drtamphuc.aiteam.os.ui.TrackingPanel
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
class TrackingDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showDialog() {
        val item = FollowUp("task:1", "Chuẩn bị buổi giảng", "Hạn hôm nay · 13:00", "Đối chiếu giáo trình", false, "Soạn nháp")
        compose.setContent { OsTheme { TrackingDialog(listOf(item), false, false, {}) { _, _, _, _ -> } } }
        compose.onNodeWithText("Đối chiếu giáo trình").assertExists()
        compose.onNode(isDialog()).captureRoboImage("build/anh/theo-doi.png")
    }

    @Test fun editPauseAndContinue() {
        var row by mutableStateOf(FollowUp("task:1", "Chuẩn bị buổi giảng", "Hạn hôm nay · 13:00", "", false, "Soạn nháp"))
        var prompt = ""
        val selection = mutableStateOf<FollowUp?>(null)
        compose.setContent {
            OsTheme {
                TrackingPanel(listOf(row), false, false, {}, selection) { item, action, step, saved ->
                    when (action) {
                        "step" -> row = item.copy(step = step)
                        "pause" -> row = item.copy(paused = true)
                        "resume" -> row = item.copy(paused = false)
                        "open" -> prompt = item.prompt
                        "xong", "xoa" -> prompt = action
                    }
                    saved()
                }
            }
        }
        fun menu(chu: String) { compose.onNode(androidx.compose.ui.test.hasContentDescription("Chuẩn bị buổi giảng", substring = true)).performClick(); compose.onNodeWithText(chu).performClick() }
        menu("Thêm bước tiếp theo")
        compose.onNode(hasSetTextAction()).performTextReplacement("Đối chiếu giáo trình")
        compose.onNodeWithText("Lưu").performClick()
        compose.onNodeWithText("Đối chiếu giáo trình").assertExists()
        menu("Tạm ẩn khỏi gợi ý")
        menu("Nhắc lại việc này")
        compose.onNodeWithText("Nhờ PAOS").performClick()
        compose.runOnIdle { assertEquals("Soạn nháp", prompt) }
        // 22/12: mở ra phải xong được và xoá được ngay (xoá có hỏi lại)
        menu("Xoá việc")
        compose.onNodeWithText("Xoá").performClick()
        compose.runOnIdle { assertEquals("xoa", prompt) }
        compose.onNodeWithText("Xong").performClick()
        compose.runOnIdle { assertEquals("xong", prompt) }
    }
}
