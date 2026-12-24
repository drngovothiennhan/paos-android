package com.drtamphuc.aiteam.os

import android.content.ComponentName
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.ngay.Ngay
import com.drtamphuc.aiteam.os.ui.KhepNgayScreen
import com.drtamphuc.aiteam.os.ui.NoiMotCauScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.SangNayScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Ba màn mới chạy thật trên cơ sở dữ liệu: nói/gõ một câu, Sáng nay, Khép ngày. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h1800dp-xhdpi", application = android.app.Application::class)
class NgayManHinhTest {
    @get:Rule(order = 0) val dongCsdl = object : org.junit.rules.ExternalResource() { override fun after() = com.drtamphuc.aiteam.os.data.OsDb.reset() }
    @get:Rule(order = 1) val compose = createComposeRule()
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val repo by lazy { Repository(ctx) }
    private fun viecMo() = runBlocking { repo.dao.openTasksNow() }
    private fun ghiChu() = runBlocking { repo.dao.allNotes().filter { !it.deleted } }

    private fun cho(dieuKien: () -> Boolean) = compose.waitUntil(10_000) { dieuKien() }

    private fun goCau(cau: String) {
        compose.onNode(hasSetTextAction()).performTextInput(cau)
        compose.onNodeWithText("Lưu").performClick()
    }

    @Test fun goMotCauThanhViecRoiDoiThanhGhiChuRoiHoanTac() {
        compose.setContent { OsTheme { NoiMotCauScreen(repo, {}, ngheNgay = false) } }
        goCau("nhắc tôi mai 8h họp khoa")
        cho { viecMo().size == 1 }
        assertEquals("họp khoa", viecMo().single().title)
        assertEquals(LocalDate.now().plusDays(1).toString() + " 08:00", viecMo().single().due)

        compose.onNodeWithText("Ghi chú").performClick()
        cho { viecMo().isEmpty() && ghiChu().size == 1 }
        assertEquals("nhắc tôi mai 8h họp khoa", ghiChu().single().text)

        compose.onNodeWithText("Hoàn tác").performClick()
        cho { ghiChu().isEmpty() }
    }

    @Test fun cauHoiKhongLuuGiVaChuyenSangTroLy() {
        var den: Screen? = null
        compose.setContent { OsTheme { NoiMotCauScreen(repo, { den = it }, ngheNgay = false) } }
        goCau("phụ tử bào chế thế nào?")
        compose.onNodeWithText("Hỏi Trợ lý").performClick()
        assertEquals(Screen.ASSISTANT, den)
        assertTrue(viecMo().isEmpty() && ghiChu().isEmpty())
        assertEquals("phụ tử bào chế thế nào?", com.drtamphuc.aiteam.os.ui.Handoff.text)
    }

    @Test fun sangNayBamXongViecRoiChotBuoiSang() {
        runBlocking { repo.dao.put(Task("local-1", "Chấm bài giữa kỳ", LocalDate.now().toString(), false)) }
        compose.setContent { OsTheme { SangNayScreen(repo, {}) } }
        cho { compose.onAllNodesWithText("Chấm bài giữa kỳ").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Xong").performClick()
        cho { viecMo().isEmpty() && Ngay.xongTrongNgay(ctx, LocalDate.now()).isNotEmpty() } // kho việc ghi trước, sổ "xong" ghi ngay sau
        assertEquals(listOf("Chấm bài giữa kỳ"), Ngay.xongTrongNgay(ctx, LocalDate.now()))
        compose.onNodeWithText("Xong buổi sáng").performClick()
        compose.onNodeWithText("Xong buổi sáng. Chuỗi 1 ngày.").assertExists()
        assertEquals(1, Ngay.chuoi(ctx, LocalDate.now()))
    }

    @Test fun khepNgayDoiViecSangMaiVaGhiLoiDan() {
        runBlocking { repo.dao.put(Task("local-2", "Gửi đề thi", LocalDate.now().toString() + " 15:00", false)) }
        compose.setContent { OsTheme { KhepNgayScreen(repo, {}) } }
        cho { compose.onAllNodesWithText("Gửi đề thi").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Dời mai").performClick()
        cho { viecMo().single().due == LocalDate.now().plusDays(1).toString() + " 15:00" }
        compose.onNode(hasSetTextAction()).performTextInput("Mai mang đề đi in")
        compose.onNodeWithText("Chốt ngày").performClick()
        cho { ghiChu().size == 1 }
        compose.onNodeWithText("Đã khép ngày. Ngủ ngon.").assertExists()
        assertEquals("Mai mang đề đi in", Ngay.loiHomQua(ctx, LocalDate.now().plusDays(1)))
    }

    /** App đang nằm sẵn ở màn Nói một câu, bấm mic trên widget lần nữa thì phải nghe lại. */
    @Test fun bamMicWidgetLanNuaThiNgheLai() {
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val dv = android.content.pm.ResolveInfo().apply { serviceInfo = android.content.pm.ServiceInfo().apply { packageName = "stt"; name = "Stt" } }
        @Suppress("DEPRECATION")
        org.robolectric.Shadows.shadowOf(ctx.packageManager).addResolveInfoForIntent(android.content.Intent(android.speech.RecognitionService.SERVICE_INTERFACE), dv)
        fun may() = org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        compose.setContent { OsTheme { NoiMotCauScreen(repo, {}) } }
        compose.mainClock.advanceTimeBy(1_000)
        cho { may() != null }
        val truoc = may()
        compose.runOnIdle { com.drtamphuc.aiteam.os.ui.Handoff.noiMoi++ }
        compose.mainClock.advanceTimeBy(1_000)
        cho { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); may() !== truoc }
    }

    @Test fun moKhoaBuoiSangChiNhacMotLanMoiNgay() {
        val nm = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java))
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val sang = LocalDate.now().atTime(6, 30)
        com.drtamphuc.aiteam.os.ngay.Nhac.moKhoa(ctx, sang)
        assertEquals(1, nm.allNotifications.size)
        nm.getNotification(4601).let { assertTrue(it != null) }
        ctx.getSystemService(android.app.NotificationManager::class.java).cancelAll()
        com.drtamphuc.aiteam.os.ngay.Nhac.moKhoa(ctx, sang.plusHours(2))
        assertEquals(0, nm.allNotifications.size)
    }
}
