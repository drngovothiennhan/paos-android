package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.AssistantScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Trợ lý xoay ngang (800x360dp): phần đầu cuộn cùng hội thoại, câu hỏi và trả lời vẫn thấy được. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w800dp-h360dp-land-xhdpi", application = Application::class)
class XoayNgangTroLyTest {
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun moTroLyBatDauCuocMoiVaKhongTuMoLaiHoiThoaiCu() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val j = org.json.JSONObject().put("thread", "").put("may_chu", org.json.JSONArray())
            .put("tren_may", org.json.JSONArray().put(org.json.JSONArray(listOf("Tạng Tâm chủ gì?", "Tâm chủ huyết mạch, tàng thần."))))
        ctx.getSharedPreferences("paos_hoi_thoai", android.content.Context.MODE_PRIVATE).edit().putString("ht", j.toString()).commit()
        compose.setContent { OsTheme { Surface { AssistantScreen(Repository(ctx), entryId = 42) } } }
        compose.onNodeWithText("Tâm chủ huyết mạch", substring = true).assertDoesNotExist()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Hôm nay bạn cần làm gì?").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Hôm nay bạn cần làm gì?").assertIsDisplayed()
    }
}
