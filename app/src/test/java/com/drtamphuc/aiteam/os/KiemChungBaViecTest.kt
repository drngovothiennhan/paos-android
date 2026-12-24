package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ota.Updater
import com.drtamphuc.aiteam.os.ui.AssistantScreen
import com.drtamphuc.aiteam.os.ui.AwaitingJob
import com.drtamphuc.aiteam.os.ui.DuyetNoiHop
import com.drtamphuc.aiteam.os.ui.Gate
import com.drtamphuc.aiteam.os.ui.LichSuNoiDung
import com.drtamphuc.aiteam.os.ui.LichSuTroLy
import com.drtamphuc.aiteam.os.ui.NangPro
import com.drtamphuc.aiteam.os.ui.NangProHop
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val ANH = "C:/Users/ngank/AppData/Local/Temp/claude/s/194745764845/scratchpad/anh"
private fun cay(compose: androidx.compose.ui.test.junit4.ComposeContentTestRule, nhan: String, f: () -> Unit) {
    try { f() } catch (e: Throwable) {
        println("CHAN_DOAN $nhan cay=" + runCatching { compose.onRoot().printToString().take(1800) }.getOrElse { "khong in duoc: " + it.message })
        throw e
    }
}
/** Đợi điều kiện theo giờ thật, tự đẩy đồng hồ Compose (dùng khi tắt autoAdvance vì có vòng lặp delay). */
private fun doi(compose: androidx.compose.ui.test.junit4.ComposeContentTestRule, mili: Long = 15_000, ok: () -> Boolean) {
    val han = System.currentTimeMillis() + mili
    while (!ok() && System.currentTimeMillis() < han) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); compose.mainClock.advanceTimeBy(50); Thread.sleep(20) }
    assertTrue("điều kiện chưa đạt sau $mili ms", ok())
}
private fun chup(compose: androidx.compose.ui.test.junit4.ComposeContentTestRule, ten: String) {
    val target = if (ten in setOf("duyet-noi", "nang-pro", "da-len-pro")) compose.onNode(isDialog()) else compose.onRoot()
    target.captureRoboImage("$ANH-$ten.png")
}

/** Trợ lý dạng tin nhắn hai bên; mở cuộc cũ sau khi chọn trong Lịch sử. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class TroLyTinNhanTest {
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()
    private fun dem(chu: String) = compose.onAllNodesWithText(chu, substring = true).fetchSemanticsNodes().size

    private fun gieo(hoi: String, dap: String) {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        LichSuTroLy.ghi(ctx, LichSuTroLy.Cuoc("tin-nhan-cu", LichSuTroLy.tieuDe(hoi), System.currentTimeMillis(), "may", null,
            listOf(LichSuTroLy.Luot(hoi, dap))))
    }

    @Test fun cauHoiVaTraLoiHienThanhHaiBong() {
        gieo("Tạng Tâm chủ gì?", "Tâm chủ huyết mạch, tàng thần.")
        compose.setContent { OsTheme { Surface { AssistantScreen(Repository(ctx), entryId = 1) } } }
        compose.onAllNodesWithText("Tạng Tâm chủ gì?").assertCountEquals(0)
        compose.onNodeWithContentDescription("Lịch sử").performClick()
        compose.onNodeWithText("Lịch sử trợ lý").assertExists()
        compose.onNodeWithText("Tạng Tâm chủ gì?").performClick()
        compose.waitUntil(5_000) { dem("Tâm chủ huyết mạch") > 0 }
        compose.onNodeWithText("Tạng Tâm chủ gì?").assertExists()
        compose.onNodeWithText("Tâm chủ huyết mạch", substring = true).assertExists()
        compose.onNodeWithContentDescription("Lịch sử").assertExists()
        // Câu hỏi nằm bên phải, câu trả lời bên trái: toạ độ x của chữ hỏi lớn hơn của chữ đáp.
        val hoi = compose.onNodeWithText("Tạng Tâm chủ gì?").fetchSemanticsNode().boundsInRoot
        val dap = compose.onNodeWithText("Tâm chủ huyết mạch", substring = true).fetchSemanticsNode().boundsInRoot
        assertTrue("hỏi ${hoi.left} phải ở bên phải đáp ${dap.left}", hoi.left > dap.left)
        chup(compose, "tin-nhan")
        compose.onNodeWithContentDescription("Lịch sử").performClick()
        compose.onNodeWithText("Lịch sử trợ lý").assertExists()
    }

    @Test fun lichSuTimKhongDauVaChonDuocCuocCu() {
        LichSuTroLy.ghi(ctx, LichSuTroLy.Cuoc("c1", "Mạch trầm là gì", System.currentTimeMillis() - 5000, "may", null,
            listOf(LichSuTroLy.Luot("Mạch trầm là gì", "Mạch đè sâu mới thấy, chủ lý chứng."))))
        LichSuTroLy.ghi(ctx, LichSuTroLy.Cuoc("c2", "Lịch họp mai", System.currentTimeMillis() - 9000, "may", null,
            listOf(LichSuTroLy.Luot("Lịch họp mai", "Mai 8 giờ họp khoa."))))
        var chon: LichSuTroLy.Cuoc? = null
        compose.setContent { OsTheme { Surface { LichSuNoiDung { chon = it } } } }
        compose.onNodeWithText("Mạch trầm là gì").assertExists()
        compose.onNodeWithText("Lịch họp mai").assertExists()
        compose.onNodeWithText("2 lượt").assertDoesNotExist()
        chup(compose, "lich-su")
        compose.onNode(hasSetTextAction()).performTextInput("lich hop")
        compose.onAllNodesWithText("Mạch trầm là gì").assertCountEquals(0)
        compose.onNodeWithText("Lịch họp mai").performClick()
        assertEquals("c2", chon?.id)
        assertEquals("Mai 8 giờ họp khoa.", chon?.luot?.first()?.dap)
        // Xoá một cuộc: biến khỏi danh sách và khỏi bộ nhớ.
        compose.onNode(hasSetTextAction()).performTextInput("zzz-khong-co")
        compose.onNodeWithText("Không có cuộc nào khớp.").assertExists()
    }

    @Test fun xoaMotCuocKhoiLichSu() {
        LichSuTroLy.ghi(ctx, LichSuTroLy.Cuoc("c1", "Mạch trầm là gì", System.currentTimeMillis(), "may", null, listOf(LichSuTroLy.Luot("a", "b"))))
        compose.setContent { OsTheme { Surface { LichSuNoiDung { } } } }
        compose.onNodeWithContentDescription("Tuỳ chọn cho Mạch trầm là gì").performClick(); compose.onNodeWithText("Xoá cuộc này").performClick()
        compose.onNodeWithText("Xoá cuộc trò chuyện?").assertExists()
        compose.onNodeWithText("Huỷ").performClick()
        compose.onNodeWithText("Mạch trầm là gì").assertExists()
        assertEquals(1, LichSuTroLy.tai(ctx).size)
        compose.onNodeWithContentDescription("Tuỳ chọn cho Mạch trầm là gì").performClick(); compose.onNodeWithText("Xoá cuộc này").performClick()
        compose.onNodeWithText("Xoá cuộc trò chuyện?").assertExists()
        compose.onNodeWithText("Xoá cuộc này").performClick()
        compose.onNodeWithText("Chưa có cuộc nào", substring = true).assertExists()
        assertTrue(LichSuTroLy.tai(ctx).isEmpty())
    }

    @Test fun hoiXongThiTuLuuVaoLichSu() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        compose.setContent { OsTheme { Surface { AssistantScreen(Repository(ctx)) } } }
        compose.onNode(hasSetTextAction()).performTextInput("tính 2+3")
        compose.onNodeWithContentDescription("Gửi").performClick()
        // Việc chạy ở luồng nền theo giờ thật, còn waitUntil của Compose chạy giờ ảo: đợi theo giờ thật.
        val han = System.currentTimeMillis() + 40_000
        while (LichSuTroLy.tai(ctx).isEmpty() && System.currentTimeMillis() < han) {
            Thread.sleep(100); org.robolectric.shadows.ShadowLooper.idleMainLooper(); compose.mainClock.advanceTimeBy(100)
        }
        cay(compose, "gui") { assertTrue("chưa lưu lịch sử", LichSuTroLy.tai(ctx).isNotEmpty()) }
        val c = LichSuTroLy.tai(ctx).single()
        assertEquals("tính 2+3", c.tieuDe)
        assertEquals("tính 2+3", c.luot.first().hoi)
        assertTrue(c.luot.first().dap.isNotBlank())
    }
}

/** Hộp xin duyệt nổi lên ở mọi màn hình. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class DuyetNoiHopTest {
    @get:Rule val compose = createComposeRule()
    private fun cong(id: String) = Gate(id, "cho-duyet", "git-push", "ai-team", "đẩy bản 2.28", "origin", "main", 1, "abc123 sửa", "1 file", "", false, 0)
    private val viec = AwaitingJob("v1", "Chọn phương án triển khai", "Phương án A nhanh, B an toàn.")
    // Việc chờ chốt có ô ghi chú; ô nhập trong cửa sổ hộp thoại làm Robolectric không bao giờ "rảnh", nên chỉ thử cổng duyệt ở đây (thứ tự ưu tiên đã có DuyetNoiTest).
    private suspend fun co(c: android.content.Context) = listOf(cong("1")) to emptyList<AwaitingJob>()

    @Test fun congChoDuyetNoiLenRoiDeSauThiAn() {
        compose.mainClock.autoAdvance = false // vòng hỏi máy chủ mỗi 20 giây không bao giờ "rảnh"
        compose.setContent { OsTheme { DuyetNoiHop(dangODuyet = false, chuan = false, tai = ::co) } }
        cay(compose, "duyet") { doi(compose) { compose.onAllNodesWithText("PAOS xin sếp duyệt").fetchSemanticsNodes().isNotEmpty() } }
        compose.onNodeWithText("ai-team").assertExists()
        compose.onNodeWithText("Duyệt lần 1").assertExists()
        chup(compose, "duyet-noi")
        compose.onNodeWithText("Để sau").performClick()
        doi(compose) { compose.onAllNodesWithText("PAOS xin sếp duyệt").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun viecChoDuyetNoiDaiVanThayNutDuyetVaHuy() {
        compose.mainClock.autoAdvance = false
        val dai = AwaitingJob("v2", "tra kho tri thuc nhan sam", (1..40).joinToString("\n") { "Dòng mô tả thao tác số $it rất dài để đẩy nội dung xuống dưới." })
        suspend fun co2(c: android.content.Context) = emptyList<Gate>() to listOf(dai)
        compose.setContent { OsTheme { DuyetNoiHop(dangODuyet = false, chuan = false, tai = ::co2, coGhiChu = false) } }
        cay(compose, "duyet") { doi(compose) { compose.onAllNodesWithText("PAOS xin sếp duyệt").fetchSemanticsNodes().isNotEmpty() } }
        compose.onNodeWithText("Huỷ bỏ").assertIsDisplayed()
        compose.onNodeWithText("Duyệt").assertIsDisplayed()
        compose.onNodeWithText("Để sau").assertIsDisplayed()
    }

    @Test fun khongHienODuyetLenhHoacBanChuanHoacKhongCoViec() {
        var chay = 0
        suspend fun dem(c: android.content.Context): Pair<List<Gate>, List<AwaitingJob>> { chay++; return listOf(cong("1")) to emptyList() }
        compose.setContent { OsTheme { DuyetNoiHop(dangODuyet = true, chuan = false, tai = ::dem) } }
        compose.waitUntil(5_000) { chay > 0 }
        compose.onAllNodesWithText("PAOS xin sếp duyệt").assertCountEquals(0)
    }

    @Test fun banChuanKhongHoiMayChu() {
        var chay = 0
        suspend fun dem(c: android.content.Context): Pair<List<Gate>, List<AwaitingJob>> { chay++; return listOf(cong("1")) to emptyList() }
        compose.setContent { OsTheme { DuyetNoiHop(dangODuyet = false, chuan = true, tai = ::dem) } }
        compose.waitForIdle()
        assertEquals(0, chay)
        compose.onAllNodesWithText("PAOS xin sếp duyệt").assertCountEquals(0)
    }
}

/** Lời đề nghị nâng Pro khi nối khoá API, và lời báo sau khi nâng. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = Application::class)
class NangProHopTest {
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()
    private fun noiKhoa() { ctx.getSharedPreferences("paos_khoa", android.content.Context.MODE_PRIVATE).edit().putString("k_gemini", "x:y").commit() }
    private val ban = Updater.Release(106, "2.28.0", "", 100, "/downloads/PAOS-pro.apk", "")

    @Test fun daGhepMayThiDeNghiNangVaBamNangThiTaiVaDanhDauChoBao() {
        noiKhoa()
        var daNang: Updater.Release? = null
        compose.setContent { OsTheme { NangProHop(congKhai = true, daGhepMayChu = true, layBanPro = { ban }, nang = { _, r -> daNang = r }) } }
        compose.onNodeWithText("Nâng lên PAOS Pro?").assertExists()
        compose.onNodeWithText("Việc PAOS (đội AI)", substring = true).assertExists()
        compose.onNodeWithText("Duyệt lệnh", substring = true).assertExists()
        chup(compose, "nang-pro")
        compose.onNodeWithText("Nâng lên Pro").performClick()
        compose.waitUntil(5_000) { daNang != null }
        assertEquals(106L, daNang!!.code)
        assertTrue(NangPro.choBao(ctx))
    }

    @Test fun layKhongDuocBanProThiBaoLoiVaKhongCai() {
        noiKhoa()
        var goi = 0
        compose.setContent { OsTheme { NangProHop(congKhai = true, daGhepMayChu = true, layBanPro = { null }, nang = { _, _ -> goi++ }) } }
        compose.onNodeWithText("Nâng lên Pro").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Chưa lấy được bản Pro", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, goi)
        assertFalse(NangPro.choBao(ctx))
    }

    @Test fun deSauThiKhongHoiLai() {
        noiKhoa()
        compose.setContent { OsTheme { NangProHop(congKhai = true, daGhepMayChu = true) } }
        compose.onNodeWithText("Để sau").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Nâng lên PAOS Pro?").fetchSemanticsNodes().isEmpty() }
        assertTrue(NangPro.daTuChoi(ctx))
    }

    @Test fun chiCoKhoaAiThiKhongDeNghiPro() {
        noiKhoa()
        compose.setContent { OsTheme { NangProHop(congKhai = true, daGhepMayChu = false) } }
        compose.waitForIdle()
        compose.onAllNodesWithText("Nâng lên PAOS Pro?").assertCountEquals(0)
    }

    @Test fun sauKhiLenProBaoViecCanMayAoMotLan() {
        NangPro.datChoBao(ctx, true)
        compose.setContent { OsTheme { NangProHop(congKhai = false, daGhepMayChu = false) } }
        compose.onNodeWithText("Đã nâng lên PAOS Pro").assertExists()
        compose.onNodeWithText("Việc PAOS (đội AI)", substring = true).assertExists()
        chup(compose, "da-len-pro")
        compose.onNodeWithText("Đã hiểu").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Đã nâng lên PAOS Pro").fetchSemanticsNodes().isEmpty() }
        assertFalse(NangPro.choBao(ctx))
    }
}

/** Tải thật bản Pro từ một máy chủ giả trên máy: đúng tệp thì tới bước kiểm gói, tệp hỏng thì không cài. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TaiBanProTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun taiVeDungSha256RoiTuChoiGoiHongVaXoaGoiCongKhaiCungMa() {
        val noiDung = "khong phai apk".toByteArray()
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(noiDung).joinToString("") { "%02x".format(it) }
        val may = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        var yeuCau = 0
        may.createContext("/downloads/PAOS-pro.apk") { ex -> yeuCau++; ex.sendResponseHeaders(200, noiDung.size.toLong()); ex.responseBody.use { it.write(noiDung) } }
        may.start()
        try {
            com.drtamphuc.aiteam.WidgetApiClient.savePair(ctx, "t", "http://127.0.0.1:${may.address.port}")
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            val congKhai = File(dir, "PAOS-106.apk").apply { writeText("goi cong khai cu") }
            val r = Updater.Release(106, "2.28.0", "", noiDung.size.toLong(), "/downloads/PAOS-pro.apk", sha)
            kotlinx.coroutines.runBlocking { Updater.nangLenPro(ctx, r) }
            assertEquals("máy chủ giả phải được gọi đúng một lần", 1, yeuCau)
            val s = Updater.state.value
            assertTrue("gói không phải APK phải bị từ chối: $s", s is Updater.State.Failed)
            assertTrue((s as Updater.State.Failed).reason.contains("không đúng"))
            assertFalse("gói hỏng không được giữ lại để cài", congKhai.exists())
        } finally { may.stop(0) }
    }
}
