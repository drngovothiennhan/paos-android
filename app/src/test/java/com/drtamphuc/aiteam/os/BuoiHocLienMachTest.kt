package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TroGiang
import com.drtamphuc.aiteam.os.ui.LessonScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.TeamChat
import com.drtamphuc.aiteam.os.util.SaoLuu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/** Buổi học liền mạch (15/12): ghi theo đoạn, ghi tiếp, nhớ chỗ đang xem, chạm vào nội dung, sao lưu khi gỡ app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h812dp-xhdpi", application = android.app.Application::class)
class BuoiHocLienMachTest {
    // Đóng cơ sở dữ liệu SAU khi màn hình test đã huỷ; đóng sớm thì luồng đọc còn sống làm treo test chạy sau.
    @get:Rule(order = 0) val dongCsdl = object : org.junit.rules.ExternalResource() { override fun after() = com.drtamphuc.aiteam.os.data.OsDb.reset() }
    @get:Rule(order = 1) val compose = createComposeRule()
    private val ctx get() = RuntimeEnvironment.getApplication()
    private fun meta(token: String = "lm1", ketThuc: Boolean = true) = LessonStore.Meta(
        token, "Buổi học: Tạng phủ", 1_000L, null, emptyList(), "", ketThuc = ketThuc,
        tomTat = "## Ý chính\n- Tâm chủ huyết mạch [2:05]\n- Can chủ sơ tiết", dur = 600,
    )
    private fun amDir() = File(ctx.filesDir, "recordings").apply { mkdirs() }
    private fun tep(ten: String, chu: String) = File(amDir(), ten).apply { writeText(chu) }

    @Test fun ghepBanCuVoiDoanMoiThanhMotTep() {
        tep("cu.m4a", "A"); tep("p1.m4a", "B"); tep("p2.m4a", "C")
        val m = meta().copy(audio = "cu.m4a", doan = listOf("p1.m4a", "p2.m4a", "mat.m4a"), ketThuc = false)
        val xong = LessonStore.chot(m, amDir()) { nguon, dich -> dich.writeText(nguon.joinToString("") { it.readText() }); true }
        assertEquals("ABC", File(amDir(), xong.audio!!).readText())
        assertTrue(xong.doan.isEmpty() && xong.ketThuc)
        assertFalse(File(amDir(), "p1.m4a").exists())
    }

    @Test fun ghepHongThiKhongXoaGi() {
        tep("p1.m4a", "B"); tep("p2.m4a", "C")
        val xong = LessonStore.chot(meta().copy(audio = null, doan = listOf("p1.m4a", "p2.m4a")), amDir()) { _, _ -> false }
        assertEquals("p1.m4a", xong.audio)
        assertTrue(File(amDir(), "p1.m4a").exists() && File(amDir(), "p2.m4a").exists())
    }

    @Test fun suaNoiDungKhongDeMatPhanGhiAm() {
        LessonStore.save(ctx, meta().copy(doan = listOf("p1.m4a"), dur = 180, ketThuc = false))
        // Màn hình còn giữ bản cũ (chưa biết đoạn p1) rồi lưu ghi chú.
        LessonStore.luuNoiDung(ctx, meta().copy(notes = "hỏi lại", dur = 0))
        val lai = LessonStore.get(ctx, "lm1")!!
        assertEquals("hỏi lại", lai.notes)
        assertEquals(listOf("p1.m4a"), lai.doan)
        assertEquals(180, lai.dur)
        assertFalse(lai.ketThuc)
    }

    @Test fun traLoiTroGiangDuocGiuLai() {
        LessonStore.save(ctx, meta().copy(giang = mapOf("GIANG_LAI:1" to "Tâm là vua.")))
        assertEquals("Tâm là vua.", LessonStore.get(ctx, "lm1")!!.giang["GIANG_LAI:1"])
    }

    @Test fun chiaDoanCoMocGio() {
        val d = TroGiang.chiaDoan("## Ý chính\n- Tâm chủ huyết mạch [2:05]\n- Can chủ sơ tiết\n\n[15:00] " + "Câu giảng dài. ".repeat(100))
        assertTrue(d[0].tieuDe)
        assertEquals(125, d[1].giay)
        assertNull(d[2].giay)
        assertTrue(d.size > 4)
        assertTrue(d.drop(3).all { it.giay == 900 && it.md.length <= 620 })
        assertEquals(3723, TroGiang.giayTrong("[1:02:03] x"))
        assertEquals(listOf("2026-12-16", "2026-12-18", "2026-12-22"), TroGiang.lichOn(LocalDate.of(2026, 12, 15)))
    }

    @Test fun chamVaoDoanHienThaoTacNgayTaiCho() {
        LessonStore.save(ctx, meta()); LessonStore.nhoChu(ctx, "xem", "lm1")
        compose.setContent { OsTheme { LessonScreen() } }
        // Mở lại màn Buổi học là vào đúng buổi đang xem dở.
        compose.onNodeWithText("Tạng phủ").assertIsDisplayed()
        compose.onNodeWithText("Can chủ sơ tiết", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Giảng lại đoạn này").assertExists()
        compose.onNodeWithText("Trọng tâm").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("quan-trong", LessonStore.get(ctx, "lm1")!!.ghi.single().loai)
        compose.onNodeWithText("Đã lưu").performClick()
        compose.waitForIdle()
        assertNull(LessonStore.chu(ctx, "xem"))
    }

    @Test fun buoiDangDoKhongTuChotMaHoiGhiTiep() {
        LessonStore.save(ctx, meta("do1", ketThuc = false)); LessonStore.datDangHoc(ctx, "do1")
        compose.setContent { OsTheme { LessonScreen() } }
        compose.onNodeWithText("Ghi tiếp").assertExists()
        compose.onNodeWithText("Kết thúc & lưu").assertExists()
        compose.mainClock.advanceTimeBy(20_000)
        assertFalse(LessonStore.get(ctx, "do1")!!.ketThuc)
    }

    @Test fun mucViecRaLenhBangGiongNoi() {
        compose.setContent { OsTheme { TeamChat(Repository(ctx)) } }
        compose.onNodeWithContentDescription("Nói với PAOS").assertExists()
    }

    @Test fun saoLuuRoiKhoiPhucSauKhiGoApp() {
        val kho = SaoLuu.KhoThuMuc(File(ctx.cacheDir, "ngoai-app").apply { deleteRecursively() })
        LessonStore.save(ctx, meta()); tep("hop-1.m4a", "AM THANH")
        LessonStore.pdf(ctx, "bai.pdf").writeText("PDF")
        assertFalse(SaoLuu.coDuLieu(kho))
        SaoLuu.luu(ctx, kho)
        assertTrue(SaoLuu.coDuLieu(kho))
        // Gỡ app: mất sạch dữ liệu trong app.
        File(ctx.filesDir, "lesson").deleteRecursively(); amDir().deleteRecursively()
        assertNull(LessonStore.get(ctx, "lm1"))
        SaoLuu.khoiPhuc(ctx, kho)
        assertEquals("Buổi học: Tạng phủ", LessonStore.get(ctx, "lm1")!!.title)
        assertEquals("AM THANH", File(amDir(), "hop-1.m4a").readText())
        assertEquals("PDF", LessonStore.pdf(ctx, "bai.pdf").readText())
    }
}
