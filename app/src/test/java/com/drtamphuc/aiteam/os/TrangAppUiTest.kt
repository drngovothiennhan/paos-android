package com.drtamphuc.aiteam.os

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.drtamphuc.aiteam.os.launcher.*
import com.drtamphuc.aiteam.os.ui.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Chạm, giữ, kéo thả thật trên màn Ứng dụng: người dùng tự xếp trang, gom nhóm, ẩn, đổi chế độ. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "vi-rVN-w392dp-h850dp-xhdpi")
class TrangAppUiTest {
    @get:Rule val man = createComposeRule()
    private val c get() = RuntimeEnvironment.getApplication()
    private var toi: Screen? = null
    @Before fun moi() { CheDo.dat(c, false); TrangApp.macDinh(c); toi = null }
    @After fun don() { CheDo.dat(c, false); TrangApp.macDinh(c); HomeLayout.toggle(c, "lich-hoc", true); com.drtamphuc.aiteam.os.data.OsDb.reset() }
    private fun mo() { man.setContent { OsTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { AppsScreen { toi = it } } } }; man.waitForIdle() }
    private fun chup(t: String) { man.waitForIdle(); com.github.takahirom.roborazzi.captureScreenRoboImage("build/anh/$t.png") }
    private fun tam(t: String) = man.onNodeWithText(t).fetchSemanticsNode().boundsInRoot.center
    private fun keo(tu: String, den: Offset) { val a = tam(tu); val d = den - a
        man.onNodeWithText(tu).performTouchInput { down(center); advanceEventTime(800); for (i in 1..10) { moveBy(d / 10f, 30) } ; up() }; man.waitForIdle() }

    @Test fun chamLaMo() { mo(); man.onNodeWithText("Ghi chú").performClick(); assertEquals(Screen.NOTES, toi) }

    @Test fun keoDoiChoVaGomNhom() {
        mo(); man.onNodeWithText("Sắp xếp").performClick(); chup("sap-xep")
        keo("Ghi chú", tam("Trợ lý").let { it.copy(x = it.x - 70f) })
        assertEquals("[Ghi chú]", TrangApp.bo.trang[0].o.take(3).joinToString("") { it.app.toString() }.take(9))
        keo("Quét chữ", tam("Văn phòng"))
        val n = TrangApp.bo.trang[0].o.first { it.nhom }; assertEquals(listOf("Văn phòng", "Quét chữ"), n.app)
        assertEquals("đang sắp xếp thì không mở ứng dụng", null, toi); chup("sap-xep-nhom")
        man.onNodeWithText("Xong").performClick(); man.onNodeWithText("Nhóm mới").performClick(); chup("mo-nhom")
        man.onNodeWithText("Quét chữ").performClick(); assertEquals(Screen.SCAN, toi)
    }
    @Test fun thaSatMepThiSangTrangBen() {
        mo(); man.onNodeWithText("Sắp xếp").performClick(); val a = tam("Ghi chú"); keo("Ghi chú", Offset(780f, a.y)); assertEquals(1, TrangApp.bo.trangCua("Ghi chú"))
    }
    @Test fun giuBieuTuongMoBangChonRoiAn() {
        mo(); man.onNodeWithText("Ghi âm").performTouchInput { longClick() }; chup("bang-chon")
        man.onNodeWithText("Ẩn khỏi trang").performScrollTo().performClick(); assertTrue("Ghi âm" in TrangApp.bo.an)
        man.onNodeWithText("Ghi âm").performClick(); assertFalse("Ghi âm" in TrangApp.bo.an)
    }
    @Test fun themBotTrangVaChuyenBangNut() {
        mo(); man.onNodeWithText("Sắp xếp").performClick(); man.onNodeWithText("Ghi âm").performClick()
        man.onNodeWithText("+ Trang mới").performScrollTo().performClick(); assertEquals(4, TrangApp.bo.trang.size); assertEquals(3, TrangApp.bo.trangCua("Ghi âm"))
        man.onNodeWithText("Hoàn tác").performClick(); assertEquals(3, TrangApp.bo.trang.size)
    }
    @Test fun doiTrangBangTen() { mo(); man.onNodeWithText("Học và làm").performClick(); man.waitForIdle(); man.onNodeWithText("Kho Y khoa").assertIsDisplayed(); chup("trang-2") }
    @Test fun cheDoDonGian() { CheDo.dat(c, true); mo(); chup("don-gian"); man.onNodeWithText("Studio Video").assertDoesNotExist(); man.onNodeWithText("Mở chế độ đầy đủ").performClick(); assertFalse(CheDo.donGian) }
    @Test fun anLichHocThiThoiHienMoiNoi() {
        assertTrue(HomeLayout.coLichHoc(c)); TrangApp.lenh(c, "ẩn lịch học"); assertFalse(HomeLayout.coLichHoc(c)); assertEquals("", ChoKhung.sapToi(c))
        TrangApp.lenh(c, "hiện lịch học"); assertTrue(HomeLayout.coLichHoc(c))
    }
}
