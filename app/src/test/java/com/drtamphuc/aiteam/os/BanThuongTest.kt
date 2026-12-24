package com.drtamphuc.aiteam.os

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import com.drtamphuc.aiteam.os.ui.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Bản thường có tài khoản và khoá AI thì các ứng dụng phải mở được thật, không dẫn về trang đăng nhập máy chủ (sếp báo 24/12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp")
class BanThuongTest {
    @get:Rule val compose = createComposeRule()
    private val c get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
    @Before fun sach() { localDocs(c).listFiles()?.forEach { it.delete() } }

    @Test fun ungDungMoThat() {
        for (s in listOf(Screen.TEAM, Screen.OFFICE, Screen.FOLDER, Screen.NOTES)) assertEquals(s, Screen.thayKhiChuaNoi(s))
        for (s in listOf(Screen.PC, Screen.STUDIO, Screen.CENTER)) assertEquals(Screen.MAY_CHU, Screen.thayKhiChuaNoi(s))
        assertEquals(Screen.MAY_CHU, Screen.of("may-chu-rieng"))
    }
    @Test fun danhSachUngDung() {
        var toi: Screen? = null; var ds = emptyList<AppEntry>()
        compose.setContent { ds = appEntries { toi = it } }
        compose.waitForIdle()
        for ((ten, man) in listOf("Việc PAOS" to Screen.TEAM, "Văn phòng" to Screen.OFFICE, "Thư mục" to Screen.FOLDER, "Máy chủ riêng" to Screen.MAY_CHU)) {
            val e = ds.first { it.label == ten }; assertFalse(ten, e.cho); e.open(); assertEquals(man, toi)
        }
    }
    @Test fun doiTenBoVaLayLai() {
        val d = localDocs(c); val a = File(d, "Đơn.docx").apply { writeText("a") }; File(d, "Khác.docx").writeText("b")
        assertEquals("Đơn mới.docx", tenMoi(d, a.name, " Đơn/mới ")!!.name)
        assertEquals("Đơn mới.docx", tenMoi(d, a.name, "Đơn mới.docx")!!.name)
        assertNull(tenMoi(d, a.name, "Khác")); assertNull(tenMoi(d, a.name, "  ")); assertNull(tenMoi(d, a.name, "../"))
        val rac = boTep(a)!!; assertFalse(a.exists()); assertEquals("Đơn.docx", tenGocDaBo(rac.name))
        File(d, "Đơn.docx").writeText("moi")
        assertEquals("Đơn (2).docx", traTep(rac)!!.name); assertEquals("moi", File(d, "Đơn.docx").readText())
        assertEquals(listOf("Word", "Excel", "PowerPoint", "PDF", "Ảnh", "Khác"), listOf("a.DOCX", "a.xlsx", "a.pptx", "a.pdf", "a.jpg", "a.zip").map(::nhomTepMay))
    }
    @Test fun thuMucHienTepVaBoDuoc() {
        File(localDocs(c), "Kế hoạch.docx").writeText("a"); File(localDocs(c), "Chi tiêu.xlsx").writeText("b")
        compose.setContent { OsTheme { ThuMucMay {} } }
        compose.onNodeWithText("Tất cả · 2").assertIsDisplayed(); compose.onNodeWithText("Excel · 1").performClick()
        compose.onNodeWithText("Chi tiêu", substring = true).assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("Kế hoạch", substring = true).fetchSemanticsNodes().isEmpty())
    }
    @Test fun viecPaosHienCuocDaXong() {
        LichSuTroLy.ghi(c, LichSuTroLy.Cuoc("k1", "Soạn đơn nghỉ phép", System.currentTimeMillis(), "may", null, listOf(LichSuTroLy.Luot("Soạn đơn nghỉ phép", "Xong"))))
        compose.setContent { OsTheme { ViecTrenMay {} } }
        compose.onNodeWithText("Đang làm · 0").assertIsDisplayed(); compose.onNodeWithText("Soạn đơn nghỉ phép").assertIsDisplayed()
    }
    @Test fun mayChuRiengChiCachTuDung() {
        compose.setContent { OsTheme { MayChuRiengScreen {} } }
        compose.onNodeWithText("Nối khoá Gemini").assertIsDisplayed(); compose.onNodeWithText("Oracle Cloud").assertExists()
        assertTrue(compose.onAllNodesWithText("drtamphuc", substring = true).fetchSemanticsNodes().isEmpty())
    }
    @Test fun moWebKhongDanVeTrangDangNhap() {
        // Bản đang ghép hoặc bản Pro vẫn mở như cũ; bản thường công khai chỉ hiện hướng dẫn.
        CanKetNoi.ten = null; openWeb(c, "/login")
        if (Edition.congKhai(c)) assertNotNull(CanKetNoi.ten)
    }
}
