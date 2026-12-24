package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.work.testing.WorkManagerTestInitHelper
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.ngay.LocViec
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.TasksScreen
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w412dp-h892dp-xhdpi", application = Application::class)
class ViecDaXongTest {
    @get:Rule(order = 0) val db = object : ExternalResource() { override fun after() = OsDb.reset() }
    @get:Rule(order = 1) val ui = createComposeRule()

    @Test fun tachTrangThaiKhoiBoLocHan() {
        val nay = LocalDate.of(2026, 12, 20)
        for (han in listOf("", "2026-12-19", "2026-12-20", "2026-12-24 08:30")) {
            assertEquals(listOf(LocViec.DA_XONG), LocViec.entries.filter { it.khop(han, nay, true) })
            assertFalse(LocViec.DA_XONG.khop(han, nay, false))
        }
    }

    @Test fun moLaiTuDanhSachGiuIdVaGio() {
        val context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val repository = Repository(context)
        val task = Task("s1", "Soạn đề", "2025-10-15 14:30", true)
        runBlocking { repository.dao.put(task) }
        ui.setContent { OsTheme { TasksScreen(repository) } }
        fun doi(text: String) = ui.waitUntil(10_000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        doi("Đã xong · 1")
        ui.onNodeWithText("Soạn đề").assertDoesNotExist()
        ui.onNodeWithText("Đã xong · 1").performClick()
        ui.onNodeWithText("Hạn đã đặt · 15/10/2025 14:30").assertExists()
        ui.onNodeWithText("Mở lại việc").performClick()
        doi("Chưa xong · 1")
        ui.onNodeWithText("Chưa xong · 1").performClick()
        ui.onNodeWithText("Đổi ngày").assertExists()
        assertEquals(task.copy(done = false, dirty = true), runBlocking { repository.dao.allTasks().single() })
    }
}
