package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertCountEquals
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.ui.LessonScreen
import com.drtamphuc.aiteam.os.ui.OsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Màn Cuộc họp: tên mới, ghi từ giấy trắng không cần PDF, trợ giảng tự nêu trọng tâm. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w375dp-h1800dp-xhdpi", application = android.app.Application::class)
class HopManHinhTest {
    @get:Rule(order = 0) val dongCsdl = object : org.junit.rules.ExternalResource() { override fun after() = com.drtamphuc.aiteam.os.data.OsDb.reset() }
    @get:Rule(order = 1) val compose = createComposeRule()
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test fun manHinhMangTenCuocHopVaChoChonGiayThayChoPdf() {
        compose.setContent { OsTheme { LessonScreen() } }
        compose.onNodeWithText("Buổi học & họp").assertExists()
        compose.onAllNodesWithText("Buổi học").assertCountEquals(0)
        compose.onNodeWithText("Giấy ghi, PDF", substring = true).performClick()
        compose.onNodeWithContentDescription("Giấy chấm").assertExists()
        compose.onNodeWithContentDescription("Giấy kẻ").assertExists()
        compose.onNodeWithContentDescription("Mở PDF").assertExists()
    }

    @Test fun chiGhiChuTrenGiayTrangTaoCuocHopKhongCanPdfVaMoRaXem() {
        compose.setContent { OsTheme { LessonScreen() } }
        compose.onNodeWithText("Giấy ghi, PDF", substring = true).performClick()
        compose.onNodeWithContentDescription("Giấy kẻ").performClick()
        compose.onNodeWithText("Chỉ ghi chú, không ghi âm").performClick()
        compose.waitUntil(10_000) { LessonStore.all(ctx).isNotEmpty() }
        val m = LessonStore.all(ctx).single()
        assertTrue(m.title.startsWith("Cuộc họp: "))
        assertTrue(m.ketThuc)
        val tep = LessonStore.pdf(ctx, m.pdfFile!!)
        assertTrue(tep.isFile && tep.length() > 100)
        assertEquals("%PDF", String(tep.readBytes().copyOf(4)))
    }

    @Test fun trangTuNeuTrongTamTuLoiGiangKhongCanAiDanhDau() {
        val bai = "[05:10] Tâm chủ huyết mạch. Đây là ý rất quan trọng, các em cần nhớ kỹ.\n\n" +
            "[08:40] Phần này tôi nói về thời tiết hôm nay và lịch nghỉ lễ của trường, không liên quan đến bài.\n\n" +
            "[12:00] Cuối kỳ sẽ thi phần biện chứng Tâm huyết hư, chú ý phân biệt với Tâm âm hư. ".repeat(3)
        LessonStore.save(ctx, LessonStore.Meta("hop1", "Cuộc họp: Tạng Tâm", 1_000L, null, emptyList(), "", ketThuc = true, loiChep = bai))
        LessonStore.nhoChu(ctx, "xem", "hop1")
        compose.setContent { OsTheme { LessonScreen() } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Cần tập trung", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Trọng tâm", substring = true).assertExists()
    }

    @Test fun giayTrangLaPdfHopLeDungSoTrangVaOffsetXref() {
        com.drtamphuc.aiteam.os.ui.GiayTrang.Kieu.entries.forEach { k ->
            val b = com.drtamphuc.aiteam.os.ui.GiayTrang.noiDungPdf(30, k)
            val t = String(b, Charsets.ISO_8859_1)
            assertTrue(t.startsWith("%PDF-1.4") && t.trimEnd().endsWith("%%EOF"))
            assertTrue(t.contains("/Count 30"))
            val xref = t.substringAfterLast("startxref\n").substringBefore("\n").toInt()
            assertEquals("xref", t.substring(xref, xref + 4))
            // Mỗi dòng xref trỏ đúng vào "N 0 obj".
            val dong = t.substring(xref).lines().drop(3).takeWhile { it.endsWith(" n ") }
            assertEquals(2 + 1 + 30 + 30 - 0, dong.size)
            dong.forEachIndexed { i, d -> assertTrue(t.substring(d.take(10).toInt()).startsWith("${i + 1} 0 obj")) }
            assertTrue("PDF quá nặng: ${b.size}", b.size < 120_000)
        }
    }
}
