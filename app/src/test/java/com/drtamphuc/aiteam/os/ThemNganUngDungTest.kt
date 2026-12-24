package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.foundation.lazy.LazyColumn
import com.drtamphuc.aiteam.os.ui.deviceAppsSection
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Trang Thêm chỉ giữ ô tìm ứng dụng trên máy; danh sách dài nằm ở Ngăn ứng dụng nên cuộn không lag. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class ThemNganUngDungTest {
    @get:Rule val compose = createComposeRule()

    @Test fun chiConOTimKiemVaKhongVeDanhSachUngDung() {
        compose.setContent { OsTheme { LazyColumn { deviceAppsSection(4) } } }
        org.junit.Assert.assertEquals(2, compose.onAllNodesWithText("Tìm ứng dụng trên máy").fetchSemanticsNodes().size)
        compose.onNodeWithText("Gõ tên để tìm và mở", substring = true).assertExists()
        compose.onNodeWithText("Đang đọc danh sách ứng dụng…").assertDoesNotExist()
    }
}
