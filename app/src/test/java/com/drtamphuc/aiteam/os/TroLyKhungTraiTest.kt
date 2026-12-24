package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.AssistantScreen
import com.drtamphuc.aiteam.os.ui.LichSuTroLy
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Kiểm nghiệm mục Trợ lý mới:
 * - Mở một cuộc mới; hội thoại trước vẫn nằm trong ngăn lịch sử.
 * - Có khung lịch sử bên trái (cố định trên màn rộng), tách biệt với Việc PAOS.
 * - Header gọn, không còn dàn nút FilterChip rối rắm trên đầu khung chat.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w900dp-h600dp-land-xhdpi", application = Application::class)
class TroLyKhungTraiTest {
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun saoChepVaBang() {
        val fence = "```"
        compose.setContent { OsTheme { Surface {
            com.drtamphuc.aiteam.os.ui.MarkdownText("${fence}kt\nabc\n$fence\n| Một | Hai |\n|---|---|\n| A | B |")
        } } }
        compose.onNodeWithText("Sao chép").assertIsDisplayed()
        compose.onNodeWithText("Hai").assertIsDisplayed()
        compose.onNodeWithText("B").assertIsDisplayed()
    }

    @Test fun vaoTroLyMoCuocMoiVaGiuLichSuBenTrai() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        // Xoá cache phiên tạm, chỉ để dữ liệu trong LichSuTroLy
        ctx.getSharedPreferences("paos_hoi_thoai", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        LichSuTroLy.ghi(
            ctx,
            LichSuTroLy.Cuoc(
                id = "c-gan-nhat",
                tieuDe = "Bát cương YHCT",
                luc = 2_000_000L,
                kieu = "may",
                thread = null,
                luot = listOf(LichSuTroLy.Luot("Bát cương gồm những gì?", "Âm Dương, Biểu Lý, Hàn Nhiệt, Hư Thực.")),
            ),
        )
        compose.setContent { OsTheme { Surface { AssistantScreen(Repository(ctx), entryId = 1) } } }
        compose.onAllNodesWithText("Sửa câu hỏi", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Tạo lại", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Lịch sử trợ lý").assertIsDisplayed()
        compose.onNodeWithText("Bát cương YHCT").assertIsDisplayed()
        compose.onNodeWithContentDescription("Bắt đầu hội thoại giọng nói liên tục").assertExists()
        compose.onNodeWithContentDescription("Nói với PAOS").assertExists()
        compose.onAllNodesWithText("Âm Dương, Biểu Lý", substring = true).assertCountEquals(0)
    }
}


