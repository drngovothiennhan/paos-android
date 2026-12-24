package com.drtamphuc.aiteam.os

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.note.*
import com.drtamphuc.aiteam.os.ui.OsTheme
import com.drtamphuc.aiteam.os.ui.note.GhiBuoi
import com.drtamphuc.aiteam.os.ui.note.ManGhiChu
import com.drtamphuc.aiteam.os.ui.note.SoanGhi
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "vi-rVN-w375dp-h812dp-xhdpi")
class SoGhiTest {
    @get:Rule(order = 0) val dongCsdl = object : org.junit.rules.ExternalResource() { override fun before() = com.drtamphuc.aiteam.os.data.OsDb.reset(); override fun after() = com.drtamphuc.aiteam.os.data.OsDb.reset() }
    @get:Rule(order = 1) val man = createComposeRule()
    private val c get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private fun ngang(y: Float, a: Float = 100f, b: Float = 500f) = List(9) { Offset(a + (b - a) * it / 8, y) }
    private fun so(f: File? = null) = SoGhi(f)

    @Test fun vietHoanTacLamLai() { val s = so(); s.themNet(0, ngang(100f)); s.themNet(0, ngang(200f)); s.hoanTac(); assertEquals(1, s.trang[0].vat.size); s.lamLai(); assertEquals(2, s.trang[0].vat.size); s.hoanTac(); s.hoanTac(); assertTrue(s.trang[0].vat.isEmpty()); assertFalse(s.luiDuoc) }
    @Test fun vietTrangCuoiThiCoTrangKeTiep() { val s = so(); s.themNet(0, ngang(100f)); assertEquals(2, s.trang.size); s.hoanTac(); assertEquals(1, s.trang.size) }
    @Test fun trangVoTanTuDai() { val s = SoGhi(null, voTan = true); s.themNet(0, ngang(CAO - 100f)); assertEquals(1, s.trang.size); assertTrue(s.trang[0].cao > CAO * 1.5f) }
    @Test fun tayCaNetVaTayVung() {
        val s = so(); s.themNet(0, listOf(Offset(100f, 100f), Offset(500f, 100f))); assertTrue(s.tay(0, Offset(300f, 104f))); s.hetTay(); assertTrue(s.trang[0].vat.isEmpty()); s.hoanTac()
        s.kieuTay = KieuTay.VUNG; s.coTay = 40f; s.tay(0, Offset(300f, 100f)); s.hetTay(); val v = s.trang[0].vat.map { it as Net }; assertEquals(2, v.size)
        assertTrue("khúc trái dừng trước vết tẩy", v[0].khung().right in 270f..284f); assertTrue(v[1].khung().left in 316f..330f); s.hoanTac(); assertEquals("một lượt tẩy là một lần hoàn tác", 1, s.trang[0].vat.size)
    }
    @Test fun chiTayDaQuang() { val s = so(); s.themNet(0, ngang(100f)); s.cc = CongCu.SANG; s.themNet(0, ngang(100f)); s.chiSang = true; s.tay(0, Offset(300f, 100f)); assertEquals(1, s.trang[0].vat.size); assertFalse((s.trang[0].vat[0] as Net).but.sang) }
    @Test fun khoanhDoiMauDoiChoDoiCo() {
        val s = so(); s.themNet(0, ngang(100f)); s.themNet(0, ngang(600f)); s.khoanh(0, listOf(Offset(60f, 60f), Offset(540f, 60f), Offset(540f, 140f), Offset(60f, 140f))); assertEquals(1, s.chon.size)
        s.mauChon(0xFFD32F2F.toInt()); repeat(5) { s.bienChon(Bien(0f, 0f, 10f, 20f)) }; s.hetKeo(); val n = s.vatChon()[0] as Net; assertEquals(150f, n.p(0).x, .01f); assertEquals(200f, n.p(0).y, .01f); assertEquals(0xFFD32F2F.toInt(), n.mau)
        s.hoanTac(); assertEquals("kéo nhiều nấc vẫn là một lần hoàn tác", 100f, (s.trang[0].vat[0] as Net).p(0).x, .01f)
    }
    @Test fun chonMotPhanHayTron() { val s = so(); s.themNet(0, ngang(100f)); val v = listOf(Offset(60f, 60f), Offset(300f, 60f), Offset(300f, 140f), Offset(60f, 140f)); s.khoanh(0, v); assertEquals(1, s.chon.size); s.motPhan = false; s.khoanh(0, v); assertEquals(0, s.chon.size) }
    @Test fun chepSangGhiChuKhac() { val a = so(); a.themNet(0, ngang(100f)); a.khoanh(0, listOf(Offset(200f, 100f))); assertEquals("chạm một cái là chọn", 1, a.chon.size); a.chep(); val b = so(); b.dan(0, Offset(300f, 400f)); val k = b.trang[0].vat[0].khung(); assertEquals(300f, k.left, .1f); assertEquals(400f, k.top, .1f); assertNotEquals(a.trang[0].vat[0].id, b.trang[0].vat[0].id) }
    @Test fun nhanHinhDungVaKhongDoanBua() {
        val rung = java.util.Random(3); fun r() = rung.nextFloat() * 5 - 2.5f
        val tron = List(50) { val t = it * 2 * PI.toFloat() / 48; Offset(300 + 120 * cos(t) + r(), 300 + 112 * sin(t) + r()) }; assertEquals(HinhHoc.Dang.TRON, HinhHoc.nhanHinh(tron)?.first)
        fun canh(p: List<Offset>) = p.zipWithNext().flatMap { (a, b) -> List(14) { Offset(a.x + (b.x - a.x) * it / 14 + r(), a.y + (b.y - a.y) * it / 14 + r()) } }
        val cn = HinhHoc.nhanHinh(canh(listOf(Offset(200f, 100f), Offset(500f, 104f), Offset(503f, 300f), Offset(198f, 297f), Offset(200f, 104f)))); assertEquals(HinhHoc.Dang.CHU_NHAT, cn?.first)
        assertEquals(HinhHoc.Dang.TAM_GIAC, HinhHoc.nhanHinh(canh(listOf(Offset(300f, 100f), Offset(480f, 380f), Offset(120f, 380f), Offset(298f, 104f))))?.first)
        assertEquals(HinhHoc.Dang.THANG, HinhHoc.nhanHinh(List(20) { Offset(100f + it * 20, 200f + r()) })?.first)
        assertNull("chữ viết ngoằn ngoèo không được biến thành hình", HinhHoc.nhanHinh(List(60) { Offset(100f + it * 6, 200f + 40 * sin(it * .7f)) }))
    }
    @Test fun lamThangHang() {
        val ds = (0..1).flatMap { h -> (0..5).map { i -> Net("$h$i", But.BI, 0, 3f, floatArrayOf(100f + i * 60, 100f + h * 130 + i * 9, 130f + i * 60, 140f + h * 130 + i * 9)) } }; val ra = HinhHoc.lamThang(ds); assertEquals(12, ra.size)
        val y = ra.filter { it.id[0] == '0' }.map { it.khung().center.y }; assertTrue("hàng phải nằm ngang: $y", y.max() - y.min() < 8f)
    }
    @Test fun luuMoLaiConNguyen() {
        val f = File(c.cacheDir, "a.json").apply { delete() }; val s = SoGhi(f, MauGiay.KE); s.themNet(0, ngang(100f), List(9) { .5f }); s.them(0, HopChu("x", 10f, 20f, 300f, "Định nghĩa khí huyết", 1, dam = true)); s.them(0, Hinh("h", 1f, 2f, 3f, 4f, "a.jpg", goc = .5f)); s.danhDau(0)
        val m = SoGhi(f); assertEquals(3, m.trang[0].vat.size); assertEquals(.5f, (m.trang[0].vat[0] as Net).luc[3], .01f); assertEquals("Định nghĩa khí huyết", (m.trang[0].vat[1] as HopChu).chu); assertEquals(MauGiay.KE, m.trang[0].giay); assertTrue(m.trang[0].dau)
    }
    @Test fun mangGhiChuPdfCuSang() {
        val cu = JSONObject("""{"net":{"2":[{"m":-65536,"d":0.004,"q":false,"p":[0.1,0.5,0.2,0.5],"a":[0.3,0.7]}]},"chu":{"2":[{"x":0.3,"y":0.4,"t":"Hỏi lại","m":1}]},"vat":{"1":[{"x":0.2,"y":0.3,"w":0.4,"l":"anh","f":"a.jpg","n":"Sơ đồ"}]}}""")
        val m = GhiNet.tuBanCu(cu, { 1414f }) { java.util.UUID.randomUUID().toString() }; val n = m[2]!!.filterIsInstance<Net>().single(); assertEquals(100f, n.p(0).x, .1f); assertEquals(707f, n.p(0).y, .1f); assertEquals(4f, n.day, .01f); assertEquals(.7f, n.luc[1], .01f)
        assertEquals("Hỏi lại", m[2]!!.filterIsInstance<HopChu>().single().chu); assertEquals("a.jpg", (m[1]!!.single() as Hinh).tep)
        val s = SoGhi(null); s.trang.clear(); repeat(3) { s.trang += Trang("$it", m[it].orEmpty()) }; val t = GhiBuoi.tomLuoc(s); assertTrue(t, "Trang 3: Hỏi lại · 1 chỗ vẽ" in t && "Trang 2: 1 hình" in t)
    }
    @Test fun chuDoiOMayKhacThiGiuNetVaKhongLapHop() {
        val r = Repository(c); val id = runBlocking { r.saveNote(null, "# Bài\n\nthân cũ") }; val s = KhoGhi.mo(c, id, "# Bài\n\nthân cũ"); s.hang = null; s.themNet(0, ngang(300f)); s.them(0, HopChu("b", 100f, 500f, 300f, "hộp riêng", 1)); val t = KhoGhi.chuGop("Bài", s); assertEquals("# Bài\n\nthân cũ\n\nhộp riêng", t); KhoGhi.sua(c, id) { it.copy(chuCuoi = KhoGhi.bam(t)) }
        val m = KhoGhi.mo(c, id, t.replace("thân cũ", "thân mới")); assertEquals("thân mới", (m.trang[0].vat.first { it.id == KhoGhi.THAN } as HopChu).chu); assertEquals(1, m.trang[0].vat.count { it is Net }); assertEquals(1, m.trang[0].vat.count { it.id == "b" })
    }
    @Test fun xoaRoiKhoiPhucConNet() = runBlocking {
        val r = Repository(c); val id = r.saveNote(null, "# A\n\nb"); val s = KhoGhi.mo(c, id, "# A\n\nb"); s.hang = null; s.themNet(0, ngang(300f)); KhoGhi.vaoRac(c, r, id); assertNull(r.dao.note(id)); val moi = KhoGhi.khoiPhuc(c, r, id)!!; assertEquals("# A\n\nb", r.dao.note(moi)!!.text); assertTrue(KhoGhi.mo(c, moi, "# A\n\nb").coNet()); assertEquals(0L, KhoGhi.muc(c, moi).xoa); assertEquals(1, KhoGhi.mo(c, moi, "# A\n\nb").trang[0].vat.count { it is Net })
    }
    @Test fun maMoiTuMayChuGiuNetVaThuMuc() { val t = KhoGhi.taoThuMuc(c, "Nội", 1); KhoGhi.sua(c, "local-1") { it.copy(thuMuc = t) }; val s = KhoGhi.mo(c, "local-1", "# x"); s.hang = null; s.themNet(0, ngang(9f)); KhoGhi.doiMa(c, "local-1", "gc-9"); assertEquals(t, KhoGhi.muc(c, "gc-9").thuMuc); assertTrue(KhoGhi.tepNet(c, "gc-9").isFile); assertEquals("gc-9", KhoGhi.ma("local-1")) }
    @Test fun xuongDongTiepDanhSachVaCanLe() {
        fun x(t: String) = com.drtamphuc.aiteam.os.ui.note.tiepDanhSach(androidx.compose.ui.text.input.TextFieldValue(t, androidx.compose.ui.text.TextRange(t.length))).text
        assertEquals("- a\n- ", x("- a\n")); assertEquals("  9. b\n  10. ", x("  9. b\n")); assertEquals("- [x] c\n- [ ] ", x("- [x] c\n")); assertEquals("a\n", x("a\n- \n")); assertEquals("thường\n", x("thường\n")); assertEquals("\n", x("\n"))
        val s = so(); val go = com.drtamphuc.aiteam.os.ui.note.GoChu(s); go.mo(0, HopChu("h", 0f, 0f, 500f, "", 1)); go.dat(androidx.compose.ui.text.input.TextFieldValue("a\nb", androidx.compose.ui.text.TextRange(0, 3))); go.dauDong("1. "); assertEquals("1. a\n2. b", go.o.text); go.dauDong("- "); assertEquals("- a\n- b", go.o.text); go.dauDong("- "); assertEquals("a\nb", go.o.text); go.dauDong(">"); assertEquals("  a", go.o.text.lines()[0])
        go.doi { it.copy(canh = 2) }; val f = File(c.cacheDir, "canh.json").apply { delete() }; val m = SoGhi(f); m.them(0, go.hop()!!); assertEquals(2, (SoGhi(f).trang[0].vat[0] as HopChu).canh)
    }
    @Test @Config(qualifiers = "vi-rVN-w1280dp-h800dp-land-xhdpi") fun mayTinhBangThanhTrenChonMau() { val s = so(); s.cc = CongCu.BUT; man.setContent { OsTheme { SoanGhi(s, KhungNhin(), KhoAnh(null) { null }, Modifier.fillMaxSize()) } }; man.onNodeWithContentDescription("Bút").performClick(); man.onRoot().captureRoboImage("build/anh/ghi-7-tablet-but.png"); man.onNodeWithContentDescription("Màu tự chọn").performClick(); man.onNodeWithText("Sắc màu").assertIsDisplayed(); man.onNodeWithText("Dùng").performClick() }
    @Test fun dinhDangChuTroLy() { val x = VeTrang.dinhDang("## Tên\n- **đậm** và *nghiêng*\n- [ ] việc\n| a | b |\n|---|---|", 30f).toString(); assertEquals("Tên\n•  đậm và nghiêng\n☐  việc\na  │  b\n────────", x); val h = HopChu("a", 0f, 0f, 500f, "x\n- [ ] việc", 0); val l = VeTrang.boChu(h); assertEquals("x\n- [x] việc", VeTrang.chamO(h, 5f, l.getLineTop(1) + 3f)) }

    @Test fun ngonTayVietTayChonTrenManHinh() {
        val s = so(); val kn = KhungNhin(); man.setContent { OsTheme { SoanGhi(s, kn, KhoAnh(null) { null }, Modifier.fillMaxSize()) } }; val t = man.onNodeWithContentDescription("Trang ghi chú")
        But.entries.filter { !it.sang }.forEachIndexed { i, b -> man.runOnIdle { s.but = b; s.mauBut[b] = SoGhi.MAU[i + 2]; s.dayBut[b] = b.day * 1.6f }; t.performTouchInput { down(Offset(80f, 120f + i * 90)); repeat(30) { moveTo(Offset(80f + it * 18, 120f + i * 90 + 30 * sin(it * .5f))) }; up() } }
        man.onNodeWithContentDescription("Dạ quang").performClick(); t.performTouchInput { swipe(Offset(80f, 120f), Offset(600f, 120f), 300) }; man.runOnIdle { assertEquals(6, s.trang[0].vat.size); assertTrue((s.trang[0].vat.last() as Net).but.sang) }
        man.onRoot().captureRoboImage("build/anh/ghi-1-viet.png"); man.onNodeWithContentDescription("Bút").performClick(); man.onNodeWithContentDescription("Bút").performClick(); man.onNodeWithText("Thư pháp").assertIsDisplayed(); man.onRoot().captureRoboImage("build/anh/ghi-2-but.png")
        man.onNodeWithContentDescription("Chọn vùng").performClick(); t.performTouchInput { down(Offset(40f, 260f)); listOf(Offset(690f, 260f), Offset(690f, 430f), Offset(40f, 430f), Offset(40f, 262f)).forEach { moveTo(it) }; up() }
        man.onNodeWithText("Thẳng hàng").assertIsDisplayed(); man.onRoot().captureRoboImage("build/anh/ghi-3-chon.png"); val truoc = s.khungChon()!!.center; t.performTouchInput { swipe(Offset(350f, 340f), Offset(400f, 500f), 300) }; man.runOnIdle { assertTrue("kéo phải dời", s.khungChon()!!.center.y - truoc.y > 100f) }
        man.onNodeWithText("Xoá").performClick(); val con = s.trang[0].vat.size; man.onNodeWithContentDescription("Hoàn tác").performClick(); man.runOnIdle { assertTrue(s.trang[0].vat.size > con) }
        man.onNodeWithContentDescription("Tẩy").performClick(); t.performTouchInput { swipe(Offset(300f, 80f), Offset(300f, 700f), 400) }; man.runOnIdle { assertTrue("tẩy phải xoá", s.trang[0].vat.size < 3) }
    }
    /** Vuốt trên chữ: trang chạy theo tay và trượt tiếp khi thả, cả lúc đang gõ. Chạm vẫn đặt con trỏ, giữ lâu rồi kéo vẫn là chọn chữ. */
    @Test fun vuotTrenChuThiTrangTruot() {
        for (dangGo in listOf(false, true)) {
            val s = SoGhi(null, voTan = true); val chu = List(120) { "Dòng chữ thứ $it trong ghi chú dài" }.joinToString("\n"); val h = HopChu("t", 56f, 48f, 888f, chu, 0xFF1B1B1F.toInt(), 30f); s.them(0, h.copy(cao = VeTrang.caoChu(h))); s.hetGop()
            kiem.value = s to KhungNhin()
            if (!daDat) { daDat = true; man.setContent { val (a, b) = kiem.value!!; androidx.compose.runtime.key(a) { OsTheme { SoanGhi(a, b, KhoAnh(null) { null }, Modifier.fillMaxSize()) } } } }
            s.cc = CongCu.CHU; man.waitForIdle(); val kn = kiem.value!!.second
            if (dangGo) { man.onNodeWithContentDescription("Trang ghi chú").performTouchInput { down(Offset(300f, 300f)); up() }; man.waitForIdle() }
            val o = man.onNodeWithContentDescription(if (dangGo) "Ô gõ chữ" else "Trang ghi chú"); val y0 = kn.y
            man.mainClock.autoAdvance = false
            o.performTouchInput { down(Offset(300f, 900f)); repeat(8) { moveBy(Offset(0f, -50f), 12) }; up() }
            val tha = kn.y; assertTrue("trang theo tay ($dangGo) ${tha - y0}", tha - y0 in 340f..440f)
            man.mainClock.advanceTimeBy(300); val giua = kn.y; assertTrue("thả tay còn trượt ($dangGo) ${giua - tha}", giua - tha > 120f)
            man.mainClock.advanceTimeBy(4000); val cuoi = kn.y; assertTrue("trượt dài rồi dừng", cuoi > giua); man.mainClock.advanceTimeBy(500); assertEquals(cuoi, kn.y, 0.5f)
            // Dừng tay rồi mới nhấc: không trượt. Kéo ngược về đầu trang: dừng ở mép.
            man.onNodeWithContentDescription("Trang ghi chú").let { t -> if (!dangGo) { t.performTouchInput { down(Offset(300f, 900f)); repeat(4) { moveBy(Offset(0f, -40f), 12) }; advanceEventTime(200); up() }; val d = kn.y; man.mainClock.advanceTimeBy(600); assertEquals("nhấc sau khi dừng", d, kn.y, 1f) } }
            man.mainClock.autoAdvance = true
        }
    }
    private val kiem = androidx.compose.runtime.mutableStateOf<Pair<SoGhi, KhungNhin>?>(null); private var daDat = false

    @Test fun haiNgonPhongKhongDeLaiNet() { val s = so(); val kn = KhungNhin(); man.setContent { OsTheme { SoanGhi(s, kn, KhoAnh(null) { null }, Modifier.fillMaxSize()) } }
        man.onNodeWithContentDescription("Trang ghi chú").performTouchInput { down(0, Offset(300f, 400f)); down(1, Offset(400f, 400f)); repeat(10) { updatePointerTo(0, Offset(300f - it * 10, 400f)); updatePointerTo(1, Offset(400f + it * 10, 400f)); move() }; up(0); up(1) }; man.runOnIdle { assertTrue(kn.phong > 1.5f); assertTrue(s.trang[0].vat.isEmpty()) } }
    @Test fun goChuRoiQuayRaThayTrongDanhSach() {
        val r = Repository(c); man.setContent { OsTheme { ManGhiChu(r) } }; man.onNodeWithContentDescription("Ghi chú mới").performClick(); man.onNodeWithContentDescription("Tiêu đề").performTextInput("Mua đồ"); man.onNodeWithContentDescription("Trang ghi chú").performTouchInput { down(Offset(200f, 200f)); up() }
        man.onNodeWithContentDescription("Ô gõ chữ").performTextInput("- [ ] sữa\n- [ ] **trứng**"); man.waitForIdle(); man.onRoot().captureRoboImage("build/anh/ghi-4-go.png"); man.onNodeWithContentDescription("Quay lại").performClick()
        val n = runBlocking { var x = r.dao.allNotes().firstOrNull(); repeat(40) { if (x == null) { Thread.sleep(50); x = r.dao.allNotes().firstOrNull() } }; x }; assertEquals("# Mua đồ\n\n- [ ] sữa\n- [ ] **trứng**", n!!.text)
        man.waitUntil(5000) { man.onAllNodes(androidx.compose.ui.test.hasContentDescription("Ghi chú Mua đồ")).fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun danhSach() = chupDanhSach("ghi-5-danh-sach")
    @Test @Config(qualifiers = "vi-rVN-w1280dp-h800dp-land-xhdpi") fun danhSachMayTinhBang() = chupDanhSach("ghi-6-may-tinh-bang")
    private fun chupDanhSach(ten: String) {
        val r = Repository(c); val tm = KhoGhi.taoThuMuc(c, "Nội khoa", SoGhi.MAU[7]); KhoGhi.taoThuMuc(c, "Ôn thi", SoGhi.MAU[2], tm)
        listOf("# Bát cương\n\n- **Biểu lý**: vị trí bệnh\n- Hàn nhiệt\n- Hư thực", "# Đi chợ\n\n- [ ] sữa\n- [x] trứng", "# Họp khoa\n\nThống nhất lịch trực tuần sau.", "# Mật khẩu wifi\n\nabc").forEachIndexed { i, t -> val id = runBlocking { r.saveNote(null, t) }; val s = KhoGhi.mo(c, id, t, MauGiay.entries[i * 2]); s.hang = null; if (i % 2 == 0) { s.but = But.MAY; s.dayBut[But.MAY] = 9f; repeat(4) { k -> s.themNet(0, List(60) { Offset(120f + it * 12, 420f + k * 130 + 34 * sin(it * .6f + k)) }) } }; KhoGhi.sua(c, id) { it.copy(thuMuc = if (i < 2) tm else "", sao = i == 0, khoa = i == 3) } }
        man.setContent { OsTheme { ManGhiChu(r) } }; man.waitUntil(8000) { man.onAllNodes(androidx.compose.ui.test.hasContentDescription("Ghi chú Bát cương")).fetchSemanticsNodes().isNotEmpty() }; Thread.sleep(1500); man.waitForIdle(); man.onRoot().captureRoboImage("build/anh/$ten.png")
    }
    // PdfDocument của máy ảo test không dựng được PDF, nên ở đây chỉ thử phần cắt trang; tệp PDF phải thử trên máy.
    @Test fun xuatPdfCatTrangDai() { val s = SoGhi(null, voTan = true); s.themNet(0, ngang(CAO * 1.4f)); assertEquals(listOf(0f to CAO, CAO to CAO), KhoGhi.cat(s.trang[0])); assertEquals(listOf(0f to 700f), KhoGhi.cat(Trang("", cao = 700f, pdf = 0))) }
    @Test fun mauGiayVeDuoc() { val b = MauGiay.entries.map { VeTrang.anhNho(Trang("", giay = it), 240, null) { null } }; assertTrue(b.all { it.width == 240 }) }
}
