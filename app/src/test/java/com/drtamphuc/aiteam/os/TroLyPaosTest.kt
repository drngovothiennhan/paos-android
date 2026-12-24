package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.AssistantScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Máy chỉ có PAOS Brain (không có mô hình viết chữ): câu trả lời phải hiện, và chỉ báo "đang dùng PAOS Brain" ở câu đầu. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class TroLyPaosTest {
    @get:Rule val compose = createComposeRule()

    @Test fun matMangBaoMotDongRoiVanTraLoi() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        // Có PAOS Brain lite trên máy; điện thoại mất mạng.
        ModelPack.dir(ctx, ModelPack.BRAIN).mkdirs()
        ModelPack.model(ctx, ModelPack.BRAIN).writeText("x")
        File(ModelPack.dir(ctx, ModelPack.BRAIN), ".ok").writeText("x\n1")
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        org.robolectric.Shadows.shadowOf(cm).setDefaultNetworkActive(false)
        org.robolectric.Shadows.shadowOf(cm).setActiveNetworkInfo(null)
        val repo = Repository(ctx)
        compose.setContent { OsTheme { Surface { AssistantScreen(repo, entryId = 1) } } }

        fun dem(chu: String) = compose.onAllNodesWithText(chu, substring = true).fetchSemanticsNodes().size
        val dong = "Hiện không có mạng, PAOS đang trả lời bằng AI local trên máy."
        compose.waitUntil(10_000) { dem(dong) == 1 }
        org.junit.Assert.assertEquals(0, dem("Riêng tư"))
        for ((cau, kq) in listOf("tính 2+3" to "5", "tính 4+5" to "9")) {
            compose.onAllNodes(hasSetTextAction())[0].performTextInput(cau)
            compose.onNodeWithContentDescription("Gửi").performClick()
            compose.waitUntil(10_000) { dem(cau) > 0 && dem("✓") > 0 && dem(kq) > 0 }
            org.junit.Assert.assertEquals(1, dem(dong))
        }
    }
}
