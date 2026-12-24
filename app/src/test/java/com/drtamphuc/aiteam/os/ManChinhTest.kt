package com.drtamphuc.aiteam.os

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.launcher.*
import com.drtamphuc.aiteam.os.ui.*
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Màn hình chính khi PAOS làm launcher: xếp lưới, dồn trang, vuốt mở ngăn ứng dụng, giữ kéo đổi chỗ, widget. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "vi-rVN-w392dp-h850dp-xhdpi")
class ManChinhTest {
    @get:Rule val man = createComposeRule()
    private val c get() = RuntimeEnvironment.getApplication()
    private var toi: Screen? = null
    private val ten = listOf("Điện thoại" to "com.a.dialer", "Tin nhắn" to "com.a.mms", "Zalo" to "com.zing.zalo", "Chrome" to "com.android.chrome", "Máy ảnh" to "com.a.camera", "Thư viện" to "com.a.gallery", "YouTube" to "com.google.youtube", "Bản đồ" to "com.google.maps")

    @Before fun moi() {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        ten.forEach { (t, p) -> @Suppress("DEPRECATION") shadowOf(c.packageManager).addResolveInfoForIntent(i, ResolveInfo().apply {
            nonLocalizedLabel = t; activityInfo = ActivityInfo().apply { packageName = p; name = "$p.Main"; applicationInfo = ApplicationInfo().apply { packageName = p } } }) }
    }
    @After fun don() { OsDb.reset() }

    private fun o(k: String, c: com.drtamphuc.aiteam.os.launcher.CellO? = null) = OApp(listOf(k), cho = if (c == null) emptyMap() else mapOf(4 to c))
    private fun c(x: Int, y: Int, r: Int = 1, v: Int = 1) = com.drtamphuc.aiteam.os.launcher.CellO(x, y, r, v)

    @Test fun datTuDoGiuOTrong() {
        val r = LuoiMan.xepO(listOf(o("a", c(3, 4)), o("b"), o("w", c(0, 1, 4, 2))), 4, 5) { 1 to 1 }
        assertEquals(listOf(3, 4), listOf(r[0].cot, r[0].hang)); assertEquals(listOf(0, 0), listOf(r[1].cot, r[1].hang)); assertEquals(listOf(4, 2), listOf(r[2].rong, r[2].cao))
        // Sang lưới khác số cột: chỗ cũ không dùng, cỡ vẫn giữ.
        assertEquals(4 to 2, LuoiMan.xepO(listOf(o("w", c(0, 1, 4, 2))), 6, 5) { 1 to 1 }[0].let { it.rong to it.cao })
    }

    @Test fun oBiDeThiNhuongCacOKhacDungYen() {
        val r = LuoiMan.nhuong(mapOf("a" to c(1, 1), "b" to c(3, 3)), c(1, 1), 4, 5)!!
        assertEquals(c(3, 3), r["b"]); assertFalse(r["a"]!!.de(c(1, 1))); assertEquals(1, kotlin.math.abs(r["a"]!!.cot - 1) + kotlin.math.abs(r["a"]!!.hang - 1))
        assertNull("hết chỗ", LuoiMan.nhuong((0 until 4).associate { "k$it" to c(it % 2, it / 2) }, c(0, 0), 2, 2))
        assertNull("ra ngoài lưới", LuoiMan.nhuong(emptyMap(), c(3, 0, 2, 1), 4, 5))
    }

    @Test fun datChoGhiRoiDocLaiVaKhongMatUngDung() {
        val b = BoTrang(listOf(TrangO("A", listOf(o("a"), OApp(listOf("x", "y"), "N"))), TrangO("B", listOf(o("b")))))
        val r = b.datCho("a", 1, 4, mapOf("a" to c(2, 2), "b" to c(0, 0)))
        assertEquals(1, r.trangCua("a")); assertEquals(b.tatCa.toSet(), r.tatCa.toSet()); assertEquals(r, BoTrang.doc(r.json()))
        val n = b.datCho("x", 1, 4, mapOf("x" to c(0, 0))); assertEquals(1, n.trangCua("y")) // kéo nhóm thì đi cả nhóm
        val g = b.datCho("x", 1, 4, mapOf("x" to c(0, 0)), rieng = true); assertEquals(0, g.trangCua("y")); assertEquals(1, g.trangCua("x"))
    }


    private fun mo() {
        val kho = Repository(c)
        man.setContent { OsTheme { Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1E5B57), Color(0xFF6E8F6B), Color(0xFFD9A25F))))) {
            ManHinhChinh(kho, { toi = it }, listOf(AppEntry("Trợ lý", R.drawable.ap_tro_ly) { toi = Screen.ASSISTANT }, AppEntry("Việc hôm nay", R.drawable.ap_viec_hom_nay) { toi = Screen.TASKS },
                AppEntry("Ghi chú", R.drawable.ap_ghi_chu) { toi = Screen.NOTES }, AppEntry("Cuộc họp", R.drawable.ap_cuoc_hop) { toi = Screen.LESSON }, AppEntry("Văn phòng", R.drawable.ap_van_phong) { toi = Screen.OFFICE })) { Text("Trang Hôm nay") } } } }
        man.waitUntil(8000) { ManChinh.dock.isNotEmpty() && ManChinh.bo.trang[0].o.isNotEmpty() }
        man.mainClock.advanceTimeBy(1500); man.waitForIdle()
    }
    private fun chup(t: String) { man.waitForIdle(); captureScreenRoboImage("build/anh/$t.png") }

    @Test fun xepLuoiKhongDeLenNhau() {
        val r = LuoiMan.xep(listOf(4 to 2, 2 to 2, 1 to 1, 1 to 1, 2 to 2, 1 to 1), 4, 5)
        assertEquals(6, r.size); val o = r.flatMap { x -> (0 until x.cao).flatMap { j -> (0 until x.rong).map { i -> (x.cot + i) to (x.hang + j) } } }
        assertEquals("không ô nào đè nhau", o.size, o.toSet().size); assertTrue(o.all { it.first < 4 && it.second < 5 })
    }
    @Test fun trangDayThiDonSangTrangKeKhongMatApp() {
        val b = BoTrang(listOf(TrangO("A", (1..30).map { OApp(listOf("a$it")) }), TrangO("B", listOf(OApp(listOf("b"))))))
        val d = LuoiMan.don(b, 4, 5) { 1 to 1 }
        assertEquals(b.tatCa.toSet(), d.tatCa.toSet()); assertEquals(20, d.trang[0].o.size); assertEquals(11, d.trang[1].o.size)
        assertEquals("cỡ quá to vẫn đặt được", 1, LuoiMan.don(BoTrang(listOf(TrangO("A", listOf(OApp(listOf("w")))))), 4, 3) { 9 to 9 }.trang.size)
    }
    @Test fun lanDauCoSanUngDungHayDung() { mo(); chup("man-chinh"); assertEquals("Trợ lý", ManChinh.dock[0]); assertEquals(5, ManChinh.dock.size); man.onNodeWithText("Ghi chú").performClick(); assertEquals(Screen.NOTES, toi) }
    @Test fun vuotLenMoNganVuotXuongDong() {
        mo(); man.onRoot().performTouchInput { swipe(Offset(centerX, height * .8f), Offset(centerX, height * .3f), 160) }; man.waitForIdle()
        man.onNodeWithText("Tìm ứng dụng…").assertIsDisplayed(); chup("man-chinh-ngan")
        man.onRoot().performTouchInput { swipe(Offset(centerX, height * .4f), Offset(centerX, height * .95f), 160) }; man.waitForIdle()
        man.onNodeWithText("Tìm ứng dụng…").assertIsNotDisplayed(); man.onNodeWithText("Ghi chú").performClick(); assertEquals(Screen.NOTES, toi)
    }
    @Test fun phimHomeDongNgan() {
        mo(); man.onRoot().performTouchInput { swipe(Offset(centerX, height * .8f), Offset(centerX, height * .3f), 160) }; man.waitForIdle(); ManChinh.veNha++; man.waitForIdle()
        man.onNodeWithText("Tìm ứng dụng…").assertIsNotDisplayed()
    }
    @Test fun giuKeoDoiChoNgayDuoiNgonTay() {
        mo(); val a = man.onNodeWithText("Ghi chú").fetchSemanticsNode().boundsInRoot.center; val b = man.onNodeWithText("Việc hôm nay").fetchSemanticsNode().boundsInRoot.center
        val d = (b - a).let { it.copy(x = it.x - 75f) }
        man.onNodeWithText("Ghi chú").performTouchInput { down(center); advanceEventTime(800); repeat(12) { moveBy(d / 12f, 24) }; up() }; man.waitForIdle()
        val g = noi("Ghi chú"); val v = noi("Việc hôm nay"); assertEquals("vào đúng chỗ của ô kia", 0, g.cot); assertFalse("ô kia nhường chỗ", v.de(g))
        assertEquals("ô khác đứng yên", 2, noi("Cuộc họp").cot); assertNull("kéo thì không mở ứng dụng", toi)
    }
    private fun noi(k: String) = ManChinh.bo.trang.flatMap { it.o }.first { it.app[0] == k }.cho.values.first()
    /** Bỏ bớt [k] cho trang có chỗ trống. */
    private fun bot(vararg k: String) { ManChinh.dat(c, k.fold(ManChinh.bo) { b, x -> b.bo(x) }); man.waitForIdle() }
    @Test fun keoVaoOTrongThiChoCuDeTrong() {
        mo(); bot("p:tin"); val a = man.onNodeWithText("Ghi chú").fetchSemanticsNode().boundsInRoot.center; val b = man.onNodeWithText("Việc hôm nay").fetchSemanticsNode().boundsInRoot.center
        val oW = a.x - b.x; val h = man.onNodeWithText("Hỏi hoặc nhờ PAOS", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y; val oH = (b.y - h) / 3
        val v = noi("Việc hôm nay"); assertEquals("bỏ widget thì ô dưới đứng yên", 0 to 5, v.cot to v.hang)
        man.onNodeWithText("Ghi chú").performTouchInput { down(center); advanceEventTime(800); repeat(12) { moveBy(androidx.compose.ui.geometry.Offset(oW * 2 / 12f, -oH * 2 / 12f), 24) }; up() }; man.waitForIdle()
        assertEquals("vào đúng ô trống, các ô khác đứng yên", listOf(3 to 3, 0 to 5, 2 to 5, 3 to 5), listOf("Ghi chú", "Việc hôm nay", "Cuộc họp", "Văn phòng").map { noi(it).let { c -> c.cot to c.hang } }); chup("man-chinh-tu-do")
    }
    @Test fun giuWidgetRoiKeoCanhDeDoiCo() {
        mo(); bot("Việc hôm nay", "Ghi chú", "Cuộc họp", "Văn phòng", "p:ra-lenh", "p:dong-ho"); man.onNodeWithText("Không còn việc nào", substring = true, useUnmergedTree = true).performTouchInput { longClick() }; man.waitForIdle(); chup("man-chinh-chinh-co")
        man.onNodeWithContentDescription("Kéo cạnh phải để đổi cỡ").performTouchInput { down(center); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(60f, 0f), 20) }; up() }; man.waitForIdle()
        assertTrue("rộng thêm", noi("p:viec").rong > 2); assertFalse("ô bên không bị đè", noi("p:tin").de(noi("p:viec")))
        man.onNodeWithText("Bỏ").performClick(); man.waitForIdle(); assertFalse("p:viec" in ManChinh.bo.tatCa)
        man.onNodeWithText("Hoàn tác").performClick(); man.waitForIdle(); assertTrue("p:viec" in ManChinh.bo.tatCa)
    }
    @Test fun giuCho_trongDeChinhVaThemWidget() {
        mo(); man.onNodeWithText("Ghi chú").performTouchInput { longClick() }; man.waitForIdle(); chup("man-chinh-menu"); man.onNodeWithText("Đặt vào hàng dưới").performScrollTo().performClick()
        assertTrue("Ghi chú" in ManChinh.dock); assertEquals(5, ManChinh.dock.size)
    }
    @Test @Config(qualifiers = "vi-rVN-w360dp-h740dp-xhdpi") fun manHepChuLon() { Look.pick(c, TextSize.XLARGE); mo(); chup("man-chinh-hep"); Look.pick(c, TextSize.NORMAL) }
    @Test fun moiWidgetVeDuoc() {
        val kho = Repository(c); man.setContent { OsTheme { Column(Modifier.fillMaxSize().background(Color(0xFF2B5F5A)).padding(12.dp2())) {
            Box(Modifier.fillMaxWidth().height(170.dp2())) { WDongHo(Color.White) }; Box(Modifier.fillMaxWidth().height(80.dp2())) { WRaLenh {} }
            Row(Modifier.fillMaxWidth().height(180.dp2())) { Box(Modifier.weight(1f)) { WViec(kho) {} }; Box(Modifier.weight(1f)) { WTin {} } }
            Box(Modifier.fillMaxWidth().height(90.dp2())) { WNhanh {} }; Box(Modifier.fillMaxWidth(.5f).height(95.dp2())) { WMay {} } } } }
        chup("widget-paos")
    }
    @Test fun widgetLichVaThoiTiet() {
        val js = """{"current":{"temperature_2m":27.6,"weather_code":61},"daily":{"temperature_2m_min":[22.4,1],"temperature_2m_max":[31.5,1],"precipitation_probability_max":[70,1],"weather_code":[61,1]}}"""
        val g = com.drtamphuc.aiteam.os.ai.TinMoi.docGon(js, "Đà Lạt", 1L)!!
        assertEquals(28, g.do_); assertEquals("mưa nhẹ", g.troi); assertEquals(22, g.thap); assertEquals(70, g.mua)
        assertEquals(null, com.drtamphuc.aiteam.os.ai.TinMoi.docGon("hỏng", "a", 1L))
        val nay = System.currentTimeMillis()
        c.getSharedPreferences("thoi_tiet", 0).edit().putString("noi", "Đà Lạt").putString("json", js).putLong("luc", nay).commit()
        val kho = Repository(c)
        assertEquals("còn trong một giờ thì không gọi mạng", "Đà Lạt", com.drtamphuc.aiteam.os.ai.TinMoi.gon(c, nay = nay + 1000)!!.noi)
        man.setContent { OsTheme { Column(Modifier.fillMaxSize().background(Color(0xFF2B5F57))) {
            Row(Modifier.fillMaxWidth().height(190.dp2())) { Box(Modifier.weight(1f)) { WLich {} }; Box(Modifier.weight(1f)) { WViec(kho) {} } }
            Row(Modifier.fillMaxWidth().height(100.dp2())) { Box(Modifier.weight(1f)) { WThoiTiet() }; Box(Modifier.weight(1f)) { WMay {} } } } } }
        man.waitUntil(8000) { man.onAllNodesWithText("28°").fetchSemanticsNodes().isNotEmpty() }
        man.onNodeWithText("Cho xem lịch").assertIsDisplayed(); man.onNodeWithText("Nói để thêm").assertIsDisplayed(); chup("widget-moi")
    }
    private fun Int.dp2() = androidx.compose.ui.unit.Dp(this.toFloat())
    @Test fun goiYTheoKhungGio() {
        assertEquals("h2:", DeviceApps.khungGio(7)); assertEquals(DeviceApps.khungGio(21), DeviceApps.khungGio(23))
        assertTrue("mở ít hơn nhưng đúng giờ này thì lên trước", DeviceApps.diem(5, 5, 0.0) > DeviceApps.diem(12, 0, 0.0))
        assertTrue("lâu không mở thì tụt", DeviceApps.diem(5, 0, 30.0) < DeviceApps.diem(5, 0, 0.0)); assertEquals(0.0, DeviceApps.diem(0, 0, 0.0), 0.0)
        mo(); val may = DeviceApps.list(c); val tn = may.first { it.label == "Thư viện" }; val k = DeviceApps.khungGio(java.time.LocalTime.now().hour) + tn.key
        c.getSharedPreferences("paos_dem_mo", 0).edit().putInt(tn.key, 3).putInt(k, 3).putLong("t:" + tn.key, System.currentTimeMillis()).commit()
        assertEquals("Thư viện", DeviceApps.frequent(c, may, 4).first().label)
        ManChinh.dat(c, ManChinh.bo.bo(WidgetPaos.VIEC.khoa).bo(WidgetPaos.TIN.khoa).them(WidgetPaos.GOI_Y.khoa, 0)); man.waitForIdle()
        man.waitUntil(8000) { man.onAllNodesWithText("Thư viện").fetchSemanticsNodes().isNotEmpty() }; chup("man-chinh-goi-y")
    }
    @Test fun keoThanhChuToiDungNhom() {
        assertEquals(listOf('#' to 0, 'A' to 1, 'D' to 3), chiMucChu(listOf("360 TV", "Ảnh", "Âm nhạc", "Điện thoại", "Danh bạ")))
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        ('A'..'Z').forEach { k -> (1..3).forEach { n -> @Suppress("DEPRECATION") shadowOf(c.packageManager).addResolveInfoForIntent(i, ResolveInfo().apply {
            nonLocalizedLabel = "$k ứng $n"; activityInfo = ActivityInfo().apply { packageName = "z.$k$n"; name = "z.$k$n.M"; applicationInfo = ApplicationInfo().apply { packageName = "z.$k$n" } } }) } }
        man.setContent { OsTheme { Box(Modifier.fillMaxSize().background(Color.White)) { AppDrawerScreen() } } }
        man.waitUntil(8000) { man.onAllNodesWithContentDescription("Kéo để tới chữ cái").fetchSemanticsNodes().isNotEmpty() }
        man.onNodeWithText("Z ứng 3").assertDoesNotExist()
        man.onNodeWithContentDescription("Kéo để tới chữ cái").performTouchInput { down(topCenter); moveTo(center); moveTo(Offset(centerX, height - 2f)) }; man.waitForIdle(); chup("ngan-thanh-chu")
        man.onNodeWithContentDescription("Kéo để tới chữ cái").performTouchInput { up() }; man.waitForIdle(); man.onNodeWithText("Z ứng 3").assertIsDisplayed()
    }
}
