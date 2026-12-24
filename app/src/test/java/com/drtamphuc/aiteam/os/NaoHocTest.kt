package com.drtamphuc.aiteam.os

import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.brain.*
import com.drtamphuc.aiteam.os.brain.NaoHoc.Buoc
import com.drtamphuc.aiteam.os.brain.NaoHoc.Ket
import com.drtamphuc.aiteam.os.brain.NaoHoc.Tien
import com.drtamphuc.aiteam.os.brain.NaoHoc.Viec
import com.drtamphuc.aiteam.os.data.ChuKin
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w390dp-h1500dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NaoHocTest {
    @get:Rule val compose = createComposeRule()
    private val c get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val ngay = 86_400_000L

    @Before fun dung() {
        val k = javax.crypto.spec.SecretKeySpec(ByteArray(32) { 7 }, "AES"); ChuKin.layKhoa = { k }
        SoNao.quenBoNho(); SoNao.xoaHet(c); SoNao.datBat(c, true)
    }

    @Test fun chiaDungViecDuocHoc() {
        fun v(q: String) = SoNao.viec(c, q)
        assertEquals(Viec.DICH, v("Dịch sang tiếng Anh: tôi muốn xin nghỉ học ngày mai"))
        assertEquals(Viec.DICH, v("dich sang tieng anh: toi muon xin nghi hoc ngay mai"))
        assertEquals(Viec.HOI_CHUNG, v("Thủ đô của nước Úc là gì"))
        assertEquals(Viec.GIAI_THICH, v("Giải thích vì sao bầu trời có màu xanh"))
        assertEquals(Viec.SOAN_TIN, v("Viết tin xin cô cho nghỉ học vì ốm")); assertEquals(Viec.SOAN_TIN, v("soan giup em tin chuc mung sinh nhat co giao"))
        assertEquals(Viec.HOI_CHUNG, v("thu do cua nuoc Uc la gi"))
        for (q in listOf("Liều dùng của ma hoàng là bao nhiêu", "trieu chung cua suy tim la gi", "Tôi đau bụng hai ngày nay nên làm gì", "Tin tức mới nhất về bóng đá",
            "Giá vàng bây giờ bao nhiêu", "Hợp đồng thuê nhà cần điều khoản gì", "Tóm tắt giúp tôi", "Còn cái kia thì sao", "Soạn email rồi gửi email cho cô Lan", "Lập kế hoạch rồi xuất file word",
            "Dịch đơn thuốc này sang tiếng Anh: uống 2 viên", "ngắn hơn")) assertNull(q, v(q))
        // Dấu quyết định nghĩa: "vậy" không phải "vay", "về" không phải "vẽ", "tài liệu" không phải "liều".
        assertNotNull(v("Giải thích về hiệu ứng nhà kính, như vậy có hại không"))
    }

    @Test fun quenDungDuongCong() {
        val b = NaoHoc.Bai("a", Viec.DICH, "x", "y", 0)
        assertEquals(1.0, NaoHoc.conNho(b, 0), 1e-9)
        assertEquals(0.9, NaoHoc.conNho(b, 7 * ngay), 1e-9)
        assertTrue(NaoHoc.conNho(b, 60 * ngay) < NaoHoc.conNho(b, 30 * ngay))
        val som = NaoHoc.cung(b, true, ngay); val muon = NaoHoc.cung(b, true, 60 * ngay)
        assertTrue("ôn lúc sắp quên phải bền hơn", muon.ben > som.ben && som.ben > b.ben)
        assertTrue(NaoHoc.cung(b, false, ngay).ben < b.ben)
    }

    @Test fun baiMoiThayBaiCuVaKhongQuaDay() {
        var ds = NaoHoc.themBai(emptyList(), NaoHoc.Bai("1", Viec.HOI_CHUNG, "Thủ đô nước Úc là gì", "Sydney", 0))
        ds = NaoHoc.themBai(ds, NaoHoc.Bai("2", Viec.HOI_CHUNG, "thủ đô của nước Úc là gì vậy", "Canberra", 1))
        assertEquals(listOf("Canberra"), ds.map { it.dap })
        assertFalse("khác con số là câu khác", NaoHoc.trung("Tính lãi 5 năm của khoản này", "Tính lãi 7 năm của khoản này"))
        ds = emptyList()
        repeat(30) { ds = NaoHoc.themBai(ds, NaoHoc.Bai("d$it", if (it < 6) Viec.DICH else Viec.SOAN_TIN, "câu số $it", "x", it * ngay), 20) }
        assertEquals(20, ds.size); assertTrue(ds.count { it.viec == Viec.DICH } >= 5); assertTrue(ds.any { it.id == "d29" })
    }

    @Test fun nhoLaiDungBaiVaKhongLoDapAn() {
        val ds = listOf("Viết tin xin cô cho nghỉ học vì ốm" to "a", "Viết tin chúc mừng sinh nhật cô giáo" to "b", "Viết tin mời bạn đi cà phê" to "c", "Soạn thư cảm ơn thầy hướng dẫn" to "d")
            .map { (h, i) -> NaoHoc.Bai(i, Viec.SOAN_TIN, h, "đáp $i", 0) }
        assertEquals("a", NaoHoc.nhoLai(ds, Viec.SOAN_TIN, "soan tin xin nghi hoc vi bi om", 0).first().id)
        assertFalse("lúc thi không được thấy bài của chính đề đó", NaoHoc.nhoLai(ds, Viec.SOAN_TIN, "Viết tin xin cô cho nghỉ học vì ốm", 0, truBai = "a").any { it.id == "a" })
        val chep = ds + ds[0].copy(id = "a2", hoi = "Viết tin xin cô cho nghỉ học vì ốm nhé")
        assertFalse("bản gần trùng cũng là lộ đáp án", NaoHoc.nhoLai(chep, Viec.SOAN_TIN, "Viết tin xin cô cho nghỉ học vì ốm", 0, truBai = "a").any { it.id == "a2" })
        assertTrue(NaoHoc.nhoLai(ds, Viec.DICH, "dịch", 0).isEmpty())
    }

    @Test fun chamCungBatLoiRo() {
        fun l(v: Viec, h: String, b: String, m: String? = null) = NaoHoc.loiCung(v, h, b, m)
        assertEquals("để trống", l(Viec.HOI_CHUNG, "Thủ đô nước Úc", " "))
        assertNull(l(Viec.HOI_CHUNG, "Thủ đô nước Úc là gì", "Canberra"))
        assertEquals("từ chối", l(Viec.GIAI_THICH, "Giải thích mưa axit", "Xin lỗi, em không làm được."))
        assertEquals("mất con số", l(Viec.DICH, "Dịch: họp lúc 14:30 phòng 205", "Meeting at 14:30"))
        assertNull(l(Viec.DICH, "Dịch: họp lúc 14:30 phòng 205", "Meeting at 14:30, room 205"))
        assertEquals("thêm con số", l(Viec.TOM_TAT, "Báo cáo nói có 120 người tham gia và ai cũng hài lòng với buổi tập huấn", "Có 120 người, 95 người hài lòng"))
        assertEquals("lặp câu", l(Viec.GIAI_THICH, "Giải thích", "Đây là một câu khá dài. Đây là một câu khá dài. Đây là một câu khá dài."))
        assertEquals("không phải tiếng Việt", l(Viec.GIAI_THICH, "Giải thích mưa axit", "Acid rain is caused by emissions of sulfur dioxide and nitrogen oxide into the air."))
    }

    @Test fun tinXinLoiKhongBiCoiLaTuChoi() {
        fun l(b: String) = NaoHoc.loiCung(Viec.SOAN_TIN, "viết tin nhắn xin lỗi bạn vì đến trễ", b)
        assertNull(l("Xin lỗi cậu nhé, tớ đến trễ vì kẹt xe. Cậu chờ tớ mười phút nữa nha."))
        assertNull(l("Xin lỗi cậu, tớ không thể đến đúng giờ."))
        assertEquals("từ chối", l("Xin lỗi, em không thể soạn tin này.")); assertEquals("từ chối", l("Em không thể giúp việc này."))
    }
    @Test fun viDuCungLoaiVoiTinDangSoan() {
        val b = com.drtamphuc.aiteam.os.brain.TroLyBrain
        for (q in listOf("viet tin nhan xin loi ban vi den tre", "Viết tin nhắn xin lỗi bạn vì đến trễ")) { assertTrue(b.luatSoan(q).contains("xin lỗi bạn")); assertFalse(b.luatSoan(q).contains("thầy cô")) }
        assertEquals(b.LUAT_SOAN, b.luatSoan("viết tin nhắn xin lỗi thầy vì nghỉ học")); assertEquals(b.LUAT_SOAN, b.luatSoan("soạn tin xin nghỉ mai"))
        assertTrue(b.luatSoan("viết tin nhắn cảm ơn bạn cho mượn xe").let { "không gửi" in it && "mượn sách" in it })
        assertEquals("Xin lỗi vì đến trễ.", b.dienLyDo("Xin lỗi vì (lý do).", "viet tin nhan xin loi ban vi den tre"))
    }

    private fun vong(p: Double, r: Random, toiDa: Int): Int? { var t = Tien(); repeat(toiDa) { i -> t = NaoHoc.ghiThi(t, Ket(r.nextDouble() < p, true, i.toLong())); if (t.buoc == Buoc.XIN_PHEP) return i + 1 }; return null }

    @Test fun chiXinPhepKhiThatSuGioi() {
        val r = Random(23)
        fun tiLe(p: Double) = (1..600).count { vong(p, r, 400) != null } / 600.0
        val kem = tiLe(0.85); val bien = tiLe(0.90); val gioi = tiLe(0.99)
        println("NAO xin phep: 85%=$kem 90%=$bien 99%=$gioi")
        assertTrue("$kem", kem < 0.02); assertTrue("$bien", bien < 0.10); assertTrue("$gioi", gioi > 0.98)
        // 29 bài đúng hết vẫn chưa đủ; toàn bài luyện, không có bài thật cũng không được.
        var t = Tien(); repeat(29) { t = NaoHoc.ghiThi(t, Ket(true, true, 0)) }; assertEquals(Buoc.DANG_HOC, t.buoc)
        t = Tien(); repeat(100) { t = NaoHoc.ghiThi(t, Ket(true, false, 0)) }; assertEquals(Buoc.DANG_HOC, t.buoc)
    }

    @Test fun thanhTienBoNoiThat() {
        fun t(d: Int, s: Int) = NaoHoc.tienDo(Tien(thi = List(d) { Ket(true, true, 0) } + List(s) { Ket(false, true, 0) }))
        assertEquals(0f, NaoHoc.tienDo(Tien())); assertTrue("${t(17, 1)}", t(17, 1) in 0.25f..0.6f); assertTrue(t(29, 0) in 0.8f..0.98f)
        assertTrue("sai thì lùi", t(17, 3) < t(17, 1)); assertTrue("đúng thêm thì tiến", t(18, 1) > t(17, 1))
    }

    @Test fun lamThuSaiLaRutQuyen() {
        var t = Tien(); while (t.buoc != Buoc.XIN_PHEP) t = NaoHoc.ghiThi(t, Ket(true, true, 0))
        assertFalse("chưa cho phép thì chưa được làm", NaoHoc.duocLam(t))
        val sau = NaoHoc.deSau(t, 1000); assertEquals(Buoc.DANG_HOC, NaoHoc.ghiThi(sau, Ket(true, true, 2000)).buoc)
        assertEquals(Buoc.XIN_PHEP, NaoHoc.ghiThi(sau, Ket(true, true, 1000 + 15 * ngay)).buoc)
        t = NaoHoc.choPhep(t); assertTrue(NaoHoc.duocLam(t)); assertTrue((0..9).all { NaoHoc.canKiem(t.copy(soThu = it)) })
        val mot = NaoHoc.ghiThi(t, Ket(false, true, 0)); assertTrue("một lỗi chưa rút", NaoHoc.duocLam(mot))
        val hai = NaoHoc.ghiThi(mot, Ket(false, true, 0)); assertFalse(NaoHoc.duocLam(hai)); assertEquals(t.vong + 1, hai.vong); assertTrue(hai.thi.isEmpty())
        var tot = t; repeat(30) { tot = NaoHoc.ghiThi(tot, Ket(true, true, 0)) }; assertEquals(Buoc.THANH_THAO, tot.buoc)
        assertEquals("đổi mô hình phải thi lại", Buoc.DANG_HOC, NaoHoc.doiNao(tot.copy(nao = "a"), "b").buoc)
    }

    @Test fun tuChonCachLamTheoDiemThat() {
        assertFalse("mô hình nhỏ khởi đầu không kèm bài mẫu", NaoHoc.nenMau(Tien(), false, true)); assertTrue(NaoHoc.nenMau(Tien(), true, true))
        // Đúng số đo thật ở việc dịch: có mẫu 4/10, không mẫu 7/10.
        val t = Tien(coMau = NaoHoc.Diem(4, 10), khongMau = NaoHoc.Diem(7, 10)); assertFalse(NaoHoc.nenMau(t, true, false))
        val r = Random(5); var x = Tien(); var chonMau = 0
        repeat(200) { val m = NaoHoc.nenMau(x, false, true); if (it >= 100 && m) chonMau++; x = NaoHoc.ghiCach(x, m, r.nextDouble() < if (m) 0.95 else 0.6) }
        assertTrue("phải tự tìm ra cách tốt hơn: $chonMau", chonMau > 75)
        val bai = NaoHoc.Bai("a", Viec.DICH, "Dịch sang tiếng Việt: Please arrive 15 minutes early and bring your ID", "Vui lòng đến sớm 15 phút và mang theo giấy tờ tuỳ thân.", 0)
        assertTrue(NaoHoc.chepMau("Dịch sang tiếng Việt: We are looking forward to working with you", "Vui lòng đến sớm 15 phút và mang theo giấy tờ tuỳ thân.", listOf(bai)))
        assertFalse(NaoHoc.chepMau("Dịch sang tiếng Việt: We are looking forward to working with you", "Chúng tôi rất mong được làm việc với bạn.", listOf(bai)))
        assertTrue(NaoHoc.quaSuc(Tien(vong = 4, khongMau = NaoHoc.Diem(0, 20)))); assertFalse(NaoHoc.quaSuc(Tien(vong = 2, khongMau = NaoHoc.Diem(0, 10))))
        assertFalse("đổi mô hình thì được thi lại", NaoHoc.quaSuc(NaoHoc.doiNao(Tien(vong = 4, nao = "a", khongMau = NaoHoc.Diem(0, 20)), "b")))
    }

    @Test fun docBangChamChatChe() {
        val ok = NaoHoc.docCham("Đây ạ:\n[{\"so\":2,\"dat\":false,\"rut\":\"Giữ xưng hô\"},{\"so\":1,\"dat\":true,\"rut\":\"\"}]", 2)!!
        assertEquals(listOf(false, true), ok.map { it.dat })
        for (s in listOf("", "đạt hết", "[{\"so\":1,\"dat\":true}]", "[{\"so\":1,\"dat\":true},{\"so\":1,\"dat\":true}]", "[{\"so\":1,\"dat\":\"x\"},{\"so\":2,\"dat\":true}]")) assertNull(s, NaoHoc.docCham(s, 2))
    }

    /** Trọn vòng: AI Team trả lời → máy học, tự làm, được chấm, xin phép, làm thử, bị chê thì trả việc. */
    @Test fun tronVongHoc() = runBlocking {
        val g = ModelPack.dir(c, ModelPack.BRAIN).apply { mkdirs() }
        gia(g)
        assertNotNull("mô hình giả phải được coi là đã cài", SoNao.nao(c))
        val nguoi = listOf("Lan", "Hùng", "Mai", "Tuấn", "Hoa", "Bình", "Cúc", "Dũng")
        val cho = listOf("quán trà", "thư viện", "sân bóng", "rạp phim", "công viên")
        val he = mutableListOf<String>()
        SoNao.hoiMay = { _, _, cau, h, _ -> he += h; "Chào bạn, mình rủ bạn nhé: " + cau.substringAfter("rủ ") }
        var so = 0
        SoNao.gui = { _, de -> so = Regex("=== \\d+ ===").findAll(de).count(); "job$so" }
        SoNao.xem = { _, _ -> "done" to org.json.JSONArray((1..so).map { org.json.JSONObject().put("so", it).put("dat", true).put("rut", "") }).toString() }
        var i = 0
        for (n in nguoi) for (q in cho) {
            val cau = "Viết tin nhắn rủ $n đi $q"
            assertTrue(cau, SoNao.hocTu(c, "j${i++}", cau, "Chào $n, mình rủ $n đi $q nhé."))
            SoNao.on(c, 5); if (i % 8 == 0) { SoNao.sua(c) { it.copy(luotNgay = 0) }; SoNao.guiCham(c); SoNao.nhanDiem(c) }
        }
        assertFalse("lúc thi phải không thấy đáp án của đề", he.last().contains("Trả lời: Chào Dũng, mình rủ Dũng đi công viên"))
        assertTrue("phải có lúc thử học theo bài mẫu khác", he.any { it.contains("Bài mẫu") })
        assertEquals(Buoc.XIN_PHEP, SoNao.tai(c).tien(Viec.SOAN_TIN).buoc)
        val hoi = "Viết tin nhắn rủ Phúc đi quán trà"
        assertNull("chưa được phép", SoNao.duocLam(c, hoi))
        SoNao.choPhep(c, Viec.SOAN_TIN)
        assertEquals(Viec.SOAN_TIN, SoNao.duocLam(c, hoi))
        assertNotNull(SoNao.traLoi(c, Viec.SOAN_TIN, hoi)); assertEquals(1, SoNao.tai(c).de.count { it.kiem })
        SoNao.hoiMay = { _, _, _, _, _ -> "Xin lỗi, em không làm được" }
        assertNull("tự thấy hỏng thì giao AI Team", SoNao.traLoi(c, Viec.SOAN_TIN, hoi))
        // Đọc lại từ tệp đã mã hoá: không mất gì, không lộ chữ.
        val truoc = SoNao.tai(c); val tep = File(c.filesDir, "nao-hoc.kin").readText()
        assertFalse(tep.contains("Phúc")); SoNao.quenBoNho(); assertEquals(truoc, SoNao.tai(c))
        SoNao.biChe(c, hoi); SoNao.biChe(c, hoi)
        assertNull("bị chê hai lần là trả việc", SoNao.duocLam(c, hoi))
        g.deleteRecursively(); Unit
    }

    private fun gia(d: File) { ModelPack.model(c, ModelPack.BRAIN).writeText("0123456789"); File(d, ".ok").writeText("a".repeat(64) + "\n10\n1") }

    @Test fun chiOnKhiMayRanh() {
        assertTrue(SoNao.nenOn(true, 0, false, 4_000_000_000L))
        assertFalse(SoNao.nenOn(false, 0, false, 4_000_000_000L)); assertFalse(SoNao.nenOn(true, 1, false, 4_000_000_000L))
        assertFalse(SoNao.nenOn(true, 0, true, 4_000_000_000L)); assertFalse(SoNao.nenOn(true, 0, false, 1_000_000_000L))
    }

    @Test fun nhoDieuMoiThayDieuCu() {
        val d = LocalDate.of(2026, 12, 23); val moc = d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun m(chu: String, gio: Int) = KhongGian.Muc("m$gio", moc + gio * 3_600_000L, chu, app = KhongGian.DAN)
        val ds = listOf(m("Xe gửi ở tầng hầm B2", 8), m("Xe gửi ở bãi A1", 15), m("Mật khẩu tủ nhà là hoa sen", 9), m("Mật khẩu tủ phòng khám là hoa cúc", 10))
        val x = NhoLai.traLoi("xe tôi gửi ở đâu", ds, d)!!
        assertTrue(x, x.indexOf("bãi A1") in 0 until x.indexOf("tầng hầm B2")); assertTrue(x, "đã cũ" in x)
        val y = NhoLai.traLoi("mật khẩu tủ của tôi là gì", ds, d)!!
        assertTrue("hai chuyện khác nhau phải giữ cả hai: $y", "hoa sen" in y && "hoa cúc" in y)
    }

    @Test fun manTuHoc() {
        val nay = System.currentTimeMillis()
        fun k(dung: Int, sai: Int) = List(dung) { Ket(true, true, nay) } + List(sai) { Ket(false, true, nay) }
        SoNao.sua(c) { SoNao.So(bai = (1..24).map { NaoHoc.Bai("b$it", if (it < 12) Viec.SOAN_TIN else Viec.DICH, "Viết tin xin cô cho nghỉ học chiều nay vì ốm", "x", nay) },
            tien = mapOf(Viec.SOAN_TIN to Tien(Buoc.XIN_PHEP, thi = k(41, 1)), Viec.DICH to Tien(Buoc.LAM_THU, thi = k(38, 0), thu = k(9, 0)), Viec.VIET_LAI to Tien(thi = k(17, 1)), Viec.TOM_TAT to Tien(vong = 2, thi = k(5, 2)))) }
        compose.setContent { OsTheme { Surface { NaoScreen() } } }
        compose.onNodeWithText("Em xin làm thử").assertExists()
        compose.onRoot().captureRoboImage("build/anh/paos-tu-hoc.png")
        compose.onNodeWithText("Cho làm thử").performClick()
        assertEquals(Buoc.LAM_THU, SoNao.tai(c).tien(Viec.SOAN_TIN).buoc)
    }
}
