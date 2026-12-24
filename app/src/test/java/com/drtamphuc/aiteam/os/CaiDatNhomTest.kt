package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.drtamphuc.aiteam.os.ui.InboxItem
import com.drtamphuc.aiteam.os.ui.InboxStore
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.SettingsScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class CaiDatNhomTest {
    @get:Rule val compose = createComposeRule()

    @Test fun haiNhomGapSanVaMoDuoc() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(RuntimeEnvironment.getApplication())
        compose.setContent { OsTheme { Surface { SettingsScreen {} } } }
        fun cuonToi(chu: String) = compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(chu))
        cuonToi("Tính năng AI")
        compose.onNodeWithText("Mặt robot").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/anh/cai-dat-gon.png")
        compose.onNodeWithText("Tính năng AI").performClick()
        compose.waitForIdle()
        cuonToi("Công cụ AI mở rộng")
        compose.onRoot().captureRoboImage("build/anh/cai-dat-mo-ai.png")
    }

    /** Ba công tắc học thói quen chỉ nằm trong nhóm Tính năng AI, không còn ở màn buổi sáng. */
    @Test fun congTacHocThoiQuenNamTrongTinhNangAi() {
        val c = RuntimeEnvironment.getApplication()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(c)
        val truoc = com.drtamphuc.aiteam.os.ngay.ThoiQuen.bat(c)
        compose.setContent { OsTheme { Surface { SettingsScreen {} } } }
        fun cuonToi(m: androidx.compose.ui.test.SemanticsMatcher) = compose.onNode(hasScrollToNodeAction()).performScrollToNode(m)
        cuonToi(hasText("Tính năng AI"))
        compose.onNodeWithText("Trợ lý học từ bạn").assertDoesNotExist()
        compose.onNodeWithText("Tính năng AI").performClick()
        compose.waitForIdle()
        cuonToi(hasText("Trợ lý học từ bạn"))
        compose.onRoot().captureRoboImage("build/anh/cai-dat-hoc-thoi-quen.png")
        // Không còn công tắc: muốn đổi thì nói một câu.
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Học thói quen")).assertDoesNotExist()
        compose.runOnIdle { assertEquals(truoc, com.drtamphuc.aiteam.os.ngay.ThoiQuen.bat(c)) }
        val sang = java.io.File("src/main/java/com/drtamphuc/aiteam/os/ui/NhipNgay.kt").readText().substringAfter("fun TheBaoCaoTuan").substringBefore("fun TheHocThoiQuen")
        org.junit.Assert.assertFalse("Switch(" in sang)
    }

    /** Mốc đã xem chỉ tiến lên: tin cũ hơn không kéo mốc lùi lại. */
    @Test fun mocDaXemChiTien() {
        val c = RuntimeEnvironment.getApplication()
        fun tin(t: Long) = InboxItem("p:$t", "PAOS", "a", "b", t, t, false)
        InboxStore.daXemDanhSach(c, listOf(tin(500), tin(900)))
        InboxStore.daXemDanhSach(c, listOf(tin(100)))
        InboxStore.daXemDanhSach(c, emptyList())
        assertEquals(900L, InboxStore.mocDaXem(c))
    }
}
