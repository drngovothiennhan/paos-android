package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.work.testing.WorkManagerTestInitHelper
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.ui.*
import com.drtamphuc.aiteam.os.ui.LichSuTroLy.Cuoc
import com.drtamphuc.aiteam.os.ui.LichSuTroLy.Luot
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private val may = Cuoc("c10", "Mạch trầm", 10, "may", null, listOf(Luot("Bài giảng", "Ôn thi")))
private val chu = Cuoc("c10-m", "Biên bản", 11, "chu", "chung", listOf(Luot("Ghi chú", "Đã xong")))
private val khac = Cuoc("c30", "Họp khoa", 12, "may", null, listOf(Luot("Mời họp", "Thứ tư")))

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class KenhDuAnTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val ls = LichSuTroLy

    @Test fun tenKhongTrungVaKhongDungTenBoLoc() {
        val id = ls.datTenKenh(ctx, "  Lịch   giảng ")!!
        assertEquals("Lịch giảng", ls.kenh(ctx).ten[id])
        for (s in listOf("","   ","LỊCH GIẢNG","Mọi thứ","chưa xếp","a".repeat(49))) {
            assertNull(ls.datTenKenh(ctx, s))
        }
        assertEquals(setOf(id), ls.kenh(ctx).ten.keys)
    }

    @Test fun lichSuCuVaTimKhongDauTrongKenh() {
        ls.ghi(ctx, may)
        ls.ghi(ctx, khac)
        val id = ls.datTenKenh(ctx, "Đào tạo")!!
        ls.xepKenh(ctx, may, id)
        val ds = ls.tai(ctx)
        val k = ls.kenh(ctx)
        assertEquals(listOf(may), k.loc(ds, id, "on thi"))
        assertTrue(k.loc(ds, id, "hop").isEmpty())
        assertEquals(listOf(khac), k.loc(ds, "", ""))
        assertEquals(listOf(khac, may), k.loc(ds, null, ""))
        assertFalse(k.json().contains("Mạch trầm"))
        assertFalse(ls.json(ds).contains("Đào tạo"))
    }

    @Test fun haiNoiXuLyCungMotDuAnKhongMatKhiLuuLai() {
        val id = ls.datTenKenh(ctx, "Học")!!
        val id2 = ls.datTenKenh(ctx, "Việc")!!
        ls.ghi(ctx, may, id)
        ls.ghi(ctx, chu)
        assertEquals(listOf(chu, may), ls.kenh(ctx).loc(ls.tai(ctx), id, ""))
        ls.xepKenh(ctx, chu, id2)
        ls.ghi(ctx, may.copy(luc = 13), id)
        assertEquals(2, ls.kenh(ctx).loc(ls.tai(ctx), id2, "").size)
        assertEquals(id2, ls.datTenKenh(ctx, "Hành chính", id2))
        assertEquals("Hành chính", ls.kenh(ctx).ten[id2])
        ls.xepKenh(ctx, may, "")
        assertEquals(2, ls.kenh(ctx).loc(ls.tai(ctx), "", "").size)
        assertEquals("chung", ls.tai(ctx).single { it.id == chu.id }.thread)
    }

    @Test fun cungKenhVanTachNguCanhTungCuoc() {
        val ds = listOf(khac, chu, may)
        assertEquals(may to chu, ls.cungCuoc(ds, may))
        assertEquals(may to chu, ls.cungCuoc(ds, chu))
        assertEquals(khac to null, ls.cungCuoc(ds, khac))
        val bong = chu.copy(id = "bong-5")
        assertEquals(null to bong, ls.cungCuoc(ds, bong))
    }

    @Test fun khongGanKhiChuaCoLuotVaDonMaKhongCon() {
        val id = ls.datTenKenh(ctx, "QA")!!
        ls.ghi(ctx, may.copy(luot = emptyList()), id)
        assertTrue(ls.kenh(ctx).gan.isEmpty())
        ls.ghi(ctx, may, id)
        ls.ghi(ctx, chu)
        ls.bo(ctx, may.id)
        assertEquals(id, ls.kenh(ctx).gan[chu.maGoc])
        ls.bo(ctx, chu.id)
        assertTrue(ls.kenh(ctx).gan.isEmpty())
        assertEquals("QA", ls.kenh(ctx).ten[id])
    }

    @Test fun gioiHanLichSuKhongTichMaCu() {
        val id = ls.datTenKenh(ctx, "QA")!!
        repeat(62) { ls.ghi(ctx, khac.copy(id = "x$it", luc = it.toLong()), id) }
        assertEquals(ls.TOI_DA, ls.kenh(ctx).gan.size)
        assertFalse(ls.kenh(ctx).gan.containsKey("x0"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w412dp-h892dp-xhdpi", application = Application::class)
class KenhManHinhTest {
    @get:Rule(order = 0) val db = object : ExternalResource() { override fun after() = OsDb.reset() }
    @get:Rule(order = 1) val ui = createComposeRule()
    private val ctx get() = RuntimeEnvironment.getApplication()


    @Test fun taoVaDoiTenTuManHinh() {
        ui.setContent { OsTheme { Surface { LichSuNoiDung {} } } }
        ui.onNodeWithText("+ Kênh").performClick()
        ui.onNodeWithText("Tạo kênh").assertIsNotEnabled()
        ui.onNode(hasSetTextAction() and hasText("Tên kênh")).performTextInput("Y học")
        ui.onNodeWithText("Tạo kênh").performClick()
        val id = LichSuTroLy.kenh(ctx).ten.keys.single()
        ui.onNodeWithText("Y học").performClick()
        ui.onNodeWithText("Đổi tên kênh").performClick()
        ui.onNode(hasSetTextAction() and hasText("Y học")).performTextReplacement("Y học cơ sở")
        ui.onNodeWithText("Lưu").performClick()
        ui.onNodeWithText("Y học cơ sở").assertExists()
        assertEquals(mapOf(id to "Y học cơ sở"), LichSuTroLy.kenh(ctx).ten)
    }

    @Test fun xepLocVaBoKhoiKenhKhongXoaTroChuyen() {
        val id = LichSuTroLy.datTenKenh(ctx, "Lớp thử")!!
        LichSuTroLy.ghi(ctx, may)
        LichSuTroLy.ghi(ctx, khac)
        var mo: Cuoc? = null
        ui.setContent { OsTheme { Surface { LichSuNoiDung { mo = it } } } }
        ui.onNodeWithContentDescription("Tuỳ chọn cho Mạch trầm").performClick()
        ui.onNodeWithText("Lớp thử").performClick()
        ui.waitForIdle()
        assertEquals(id, LichSuTroLy.kenh(ctx).gan[may.maGoc])
        assertNull(mo)
        ui.onNodeWithText("Mọi thứ").performClick()
        ui.onNode(hasText("Lớp thử") and hasAnyAncestor(isPopup())).performClick()
        ui.onNodeWithText("Họp khoa").assertDoesNotExist()
        ui.onNodeWithText("Mạch trầm").performClick()
        assertEquals(may, mo)
        ui.onNodeWithContentDescription("Tuỳ chọn cho Mạch trầm").performClick()
        ui.onNodeWithText("Bỏ khỏi kênh").performClick()
        ui.onNodeWithText("Mạch trầm").assertDoesNotExist()
        assertEquals(2, LichSuTroLy.tai(ctx).size)
    }

    @Test fun taoCuocTuKenhTrongLichSu() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val id = LichSuTroLy.datTenKenh(ctx, "Dự án thử")!!
        val repo = Repository(ctx)
        ui.setContent { OsTheme { Surface { AssistantScreen(repo, entryId = 1) } } }
        ui.onNodeWithContentDescription("Lịch sử").performClick()
        ui.onNodeWithText("Mọi thứ").performClick()
        ui.onNodeWithText("Dự án thử").performClick()
        ui.onNodeWithText("+ Mới").performClick()
        ui.onNodeWithText("PAOS · Dự án thử").assertExists()
        assertTrue(LichSuTroLy.tai(ctx).isEmpty())
        ui.onNode(hasSetTextAction()).performTextInput("tính 2+3")
        ui.onNodeWithContentDescription("Gửi").assertIsEnabled().performClick()
        // ViecNen chạy theo đồng hồ hệ thống. Cho cả MainLooper và Compose xử lý kết quả.
        val han = System.nanoTime() + 40_000_000_000L
        while (LichSuTroLy.tai(ctx).isEmpty() && System.nanoTime() < han) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            ui.mainClock.advanceTimeBy(100)
            Thread.sleep(50)
        }
        assertTrue("Chưa có lịch sử sau khi gửi:\n" + ui.onRoot().printToString().takeLast(1800), LichSuTroLy.tai(ctx).isNotEmpty())
        val c = LichSuTroLy.tai(ctx).single()
        assertEquals("tính 2+3", c.tieuDe)
        assertEquals(id, LichSuTroLy.kenh(ctx).gan[c.maGoc])
    }
}
