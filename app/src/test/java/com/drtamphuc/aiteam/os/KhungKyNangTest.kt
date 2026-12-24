package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.drtamphuc.aiteam.os.brain.KyNang
import com.drtamphuc.aiteam.os.brain.KyNangKho
import com.drtamphuc.aiteam.os.brain.PaosKho
import com.drtamphuc.aiteam.os.ui.KhungKyNang
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class KhungKyNangTest {
    @get:Rule val compose = createComposeRule()

    private val goi = listOf(PaosKho.Muc("g1", "Bộ học bài", 12, 3, "1.0.0"))

    @Test fun hienHaiKhungVaDemSo() {
        compose.setContent { OsTheme { KhungKyNang(emptyList(), goi, null, { _, _ -> }, {}, {}) } }
        compose.onNodeWithText("Kỹ năng đang có (0)").assertExists()
        compose.onNodeWithText("Chưa có kỹ năng nào.").assertExists()
        compose.onNodeWithText("Gói .paos đã nạp (1)").assertExists()
        compose.onNodeWithText("Bộ học bài").assertExists()
    }

    @Test fun goGoiVaNapGoiGoiDungHamXuLy() {
        var go: String? = null; var nap = 0
        compose.setContent { OsTheme { KhungKyNang(emptyList(), goi, "Đã nạp", { _, _ -> }, { go = it.id }, { nap++ }) } }
        compose.onNodeWithText("Gỡ").performClick()
        assertEquals(null, go)
        compose.onNodeWithText("Huỷ").performClick()
        assertEquals(null, go)
        compose.onNodeWithText("Gỡ").performClick()
        compose.onNodeWithText("Xác nhận gỡ").performClick()
        assertEquals("g1", go)
        compose.onNodeWithText("Nạp gói .paos hoặc kỹ năng").performClick()
        assertEquals(1, nap)
        compose.onNodeWithText("Đã nạp").assertExists()
    }
}
