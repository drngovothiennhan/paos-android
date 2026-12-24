package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.RobotFace
import com.drtamphuc.aiteam.os.ui.RobotLook
import com.drtamphuc.aiteam.os.ui.RobotMode
import com.drtamphuc.aiteam.os.ui.RobotPickerPanel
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
class RobotPickerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun chonLichRoiXemTruocVaDungCoDinh() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("robot_mat", Context.MODE_PRIVATE).edit().clear().commit()
        compose.setContent {
            OsTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) { RobotPickerPanel() }
            }
        }
        compose.runOnIdle { assertEquals(RobotMode.FIXED, RobotLook.selection.mode); assertEquals(RobotFace.HAT, RobotLook.face) }
        compose.onNodeWithText("Ngẫu nhiên").performClick()
        compose.runOnIdle { assertEquals(RobotMode.RANDOM, RobotLook.selection.mode) }
        compose.onNodeWithText("Theo thứ").performClick()
        compose.runOnIdle { assertEquals(RobotMode.WEEKDAY, RobotLook.selection.mode) }
        compose.onRoot().captureRoboImage("build/anh/robot-lich-tuan.png")
        compose.onNode(hasText("Mây") and hasClickAction()).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(RobotMode.FIXED, RobotLook.selection.mode)
            assertEquals(RobotFace.DAM_MAY, RobotLook.saved(context))
        }
    }
}
