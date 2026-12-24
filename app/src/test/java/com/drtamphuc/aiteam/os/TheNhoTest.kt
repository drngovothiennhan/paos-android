package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.NhoLai
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import com.drtamphuc.aiteam.os.ngay.DeXuat
import com.drtamphuc.aiteam.os.ngay.HieuAnh
import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ngay.NguonAnh
import com.drtamphuc.aiteam.os.ngay.NhanHinh
import com.drtamphuc.aiteam.os.ngay.Rieng
import com.drtamphuc.aiteam.os.ngay.TheNho
import com.drtamphuc.aiteam.os.ngay.Tien
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TheNhoTest {
    private val nay = LocalDate.of(2026, 12, 23)
    private fun luc(d: LocalDate) = d.atTime(9, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun docTienTrongBienLai() {
        val bl = "Chuyển khoản thành công\nSố tiền\n1.250.000 VND\nSố dư: 8.900.000 VND\nPhí: 0 VND"
        assertEquals(1_250_000L, Tien.chinh(bl)); assertFalse(Tien.laThu(bl))
        assertEquals(120_000L, Tien.chinh("Phở 60.000đ\nTrà 10.000đ\nTổng cộng: 120.000đ"))
        assertEquals(500_000L, Tien.chinh("Bạn nhận được 500,000đ từ Lan")); assertTrue(Tien.laThu("Bạn nhận được 500,000đ từ Lan"))
        assertNull(Tien.chinh("Mã đơn 123456789, 12 người đăng ký")); assertNull(Tien.chinh("Năm 2026 có 365 ngày"))
        assertEquals("1.250.000đ", Tien.doc(1_250_000))
    }

    @Test fun theTrenMay() {
        val g = TheNho.tuMay("Thanh toán thành công\nSố tiền 85.000đ\nHighlands Coffee")
        assertEquals("Giao dịch", g.loai); assertTrue(g.tieu, "85.000đ" in g.tieu); assertTrue(g.chiTiet.contains("Số tiền" to "85.000đ"))
        val m = TheNho.tuMay("", listOf("mèo", "ghế dài"))
        assertEquals("Ảnh", m.loai); assertEquals("Ảnh mèo, ghế dài", m.tieu); assertTrue("mèo" in m.hinh)
        assertEquals("Món ăn", TheNho.tuMay("", listOf("món ăn")).loai)
        assertEquals("Tin nhắn", TheNho.tuMay("Mai lớp mình học phòng B203 nhé mọi người", nguon = "Zalo").loai)
        val rong = TheNho.tuMay(""); assertEquals("Ảnh đã lưu", rong.tieu); assertEquals("", rong.tom)
    }

    @Test fun nhanHinhChiTiengVietVaBotNhieu() {
        assertEquals(listOf("mèo"), NhanHinh.chon(listOf("Cat" to .95f, "Couscoussier" to .9f, "Chair" to .3f), false))
        assertTrue(NhanHinh.chon(listOf("Paper" to .9f, "Poster" to .85f), true).isEmpty())
        assertEquals(listOf("hoa"), NhanHinh.chon(listOf("Flower" to .9f, "Petal" to .8f), false))
    }

    @Test fun docTheAiVietDuLoiGiKem() {
        val t = TheNho.docAi("Đây là thẻ:\n```json\n{\"tieu_de\":\"Phở Thìn\",\"tom_tat\":\"Bát phở bò tái.\",\"loai\":\"món ăn\",\"hinh\":\"Bát phở kèm chanh, ớt\",\"chi_tiet\":[[\"Giá\",\"60.000đ\"],[\"Mật khẩu\",\"abc\"],[\"\",\"x\"]]}\n```", "Gemini")!!
        assertEquals("Món ăn", t.loai); assertEquals(listOf("Giá" to "60.000đ"), t.chiTiet); assertEquals("Gemini", t.tu)
        assertNull(TheNho.docAi("Tôi không đọc được ảnh.", "Gemini")); assertNull(TheNho.docAi("{\"tieu_de\":", "Gemini")); assertNull(TheNho.docAi("{}", "Gemini"))
        assertEquals(listOf("Ngày" to "25/12"), TheNho.docAi("{\"tieu_de\":\"Lịch\",\"chi_tiet\":{\"Ngày\":\"25/12\",\"Trống\":null}}", "x")!!.chiTiet)
        assertEquals("Ghi nhận", TheNho.docAi("{\"tieu_de\":\"A\",\"loai\":\"lạ hoắc\"}", "x")!!.loai)
    }

    @Test fun theGhiRaRoiDocLaiNguyenVen() {
        val t = TheNho("Tên", "Tóm", "Ảnh", "Hình mèo", listOf("a" to "b"), "Gemini")
        assertEquals(t, TheNho.doc(JSONObject(t.json().toString()))); assertNull(TheNho.doc(null))
    }

    @Test fun soCuVanDocDuocVaSoMoiGiuDuTruong() {
        val d = java.nio.file.Files.createTempDirectory("kg").toFile(); val f = java.io.File(d, "so.json")
        f.writeText("[{\"id\":\"1\",\"luc\":5,\"chu\":\"cũ\"}]")
        val cu = KhongGian.docSo(f)!!.single(); assertNull(cu.the); assertEquals("", cu.app)
        val moi = cu.copy(app = "Chrome", link = "https://a.vn", ghiChu = "nhớ", the = TheNho("T"))
        KhongGian.ghiSo(d, listOf(moi)); assertEquals(moi, KhongGian.docSo(f)!!.single())
    }

    @Test fun timDuocBangNoiDungHinh() {
        val ds = listOf(KhongGian.Muc("1", 0, "", "a.jpg", the = TheNho("Ảnh mèo", hinh = "Con mèo vàng nằm trên ghế")), KhongGian.Muc("2", 0, "Lịch thi"))
        assertEquals(listOf("1"), KhongGian.tim(ds, "meo vang").map { it.id })
    }

    @Test fun noiDungRiengTuKhongTuGui() {
        for (s in listOf("Mã OTP của bạn là 123456", "Mật khẩu wifi", "Số thẻ 4111", "Bệnh án số 12", "Số dư khả dụng")) assertTrue(s, Rieng.la(s))
        assertFalse(Rieng.la("Nộp báo cáo thực hành Dược liệu trước 17:00"))
    }

    @Test fun nhanRaAppTuTenTepAnhChup() {
        val co = listOf("com.android.chrome", "com.zing.zalo", "com.drtamphuc.aiteam")
        assertEquals("com.android.chrome", NguonAnh.goi("Screenshot_2026-12-22-23-52-19-31_40deb401b9ffe8e1df2f1cc5ba480b12.jpg", co))
        assertEquals("com.zing.zalo", NguonAnh.goi("Screenshot_2026-12-22-23-52-19-311_com.zing.zalo.jpg", co))
        assertNull(NguonAnh.goi("Screenshot_20261222_235219.png", co)); assertNull(NguonAnh.goi("Screenshot_1_com.la.hoac.jpg", co))
    }

    @Test fun chonMucLienQuanVaBoMucRiengTu() {
        val ds = listOf(KhongGian.Muc("1", 1, "Mật khẩu wifi phòng lab"), KhongGian.Muc("2", 2, "Lịch thi Dược liệu ngày 28/12"), KhongGian.Muc("3", 3, "Phở bò Nam Định"))
        assertEquals(listOf("2"), HieuAnh.lienQuan(ds, "bao giờ thi dược liệu").map { it.id })
        assertEquals(listOf("3", "2"), HieuAnh.lienQuan(ds, "xyz").map { it.id })
        assertTrue(HieuAnh.lienQuan(ds, "mật khẩu wifi").none { it.id == "1" })
        assertTrue(HieuAnh.goiY("Học tập", true).size == 3 && HieuAnh.goiY("lạ", false).isNotEmpty())
    }

    @Test fun tenLienKetDocDuocKhiTrangKhongChoDoc() {
        assertEquals("Nhân sâm · vi.wikipedia.org", HieuAnh.tenTuLink("https://vi.wikipedia.org/wiki/Nh%C3%A2n_s%C3%A2m"))
        assertEquals("Hoc y hoc co truyen · abc.vn", HieuAnh.tenTuLink("https://www.abc.vn/tin/hoc-y-hoc-co-truyen-4891234.html"))
        assertEquals("Trang youtube.com", HieuAnh.tenTuLink("https://m.youtube.com/watch?v=abc")); assertEquals("Trang a.vn", HieuAnh.tenTuLink("https://a.vn/")); assertEquals("Liên kết đã lưu", HieuAnh.tenTuLink("xx"))
    }

    @Test fun ngayTrenBienLaiKhongPhaiHen() {
        val s = "Chuyển khoản thành công\nSố tiền\n185.000 VND\nThời gian: 23/12/2026 00:40"
        val m = KhongGian.Muc("1", luc(nay), s, "a.jpg", the = TheNho.tuMay(s)); assertNull(m.hen(nay)); assertEquals("Giao dịch", m.loaiMuc(nay)); assertEquals(185_000L, m.tien)
        assertEquals("Có ngày hẹn", KhongGian.Muc("2", luc(nay), "Nộp bài 25/12/2026").loaiMuc(nay))
    }

    @Test fun tachCauNenHoiTiep() {
        val (d, h) = HieuAnh.tachHoiTiep("Tác giả là Xue Yang.\n\n>> Đăng ở tạp chí nào?\n >>Chủ đề chính là gì?\n>>")
        assertEquals("Tác giả là Xue Yang.", d); assertEquals(listOf("Đăng ở tạp chí nào?", "Chủ đề chính là gì?"), h)
        assertEquals("Chỉ có đáp án" to emptyList<String>(), HieuAnh.tachHoiTiep("Chỉ có đáp án"))
    }

    @Test fun boSuuTapTuGomVaXepTay() {
        val a = KhongGian.Muc("1", 1, "Báo cáo thực hành Dược liệu"); val b = KhongGian.Muc("2", 2, "dược phẩm, vật liệu"); val x = KhongGian.Muc("3", 3, "Phở", bo = "Dược liệu")
        assertTrue(KhongGian.thuocBo(a, "Dược liệu")); assertFalse(KhongGian.thuocBo(b, "Dược liệu")); assertTrue(KhongGian.thuocBo(x, "dược liệu")); assertFalse(KhongGian.thuocBo(a.copy(bo = "Khác"), "Dược liệu"))
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        assertEquals("Ôn thi", KhongGian.themBo(c, "  Ôn   thi ")); assertEquals("Ôn thi", KhongGian.themBo(c, "ôn thi")); assertNull(KhongGian.themBo(c, " . ")); assertEquals(listOf("Ôn thi"), KhongGian.boTuDat(c))
        KhongGian.boBo(c, "Ôn thi"); assertTrue(KhongGian.boTuDat(c).isEmpty())
    }

    @Test fun catCauDeDocTo() {
        assertEquals(listOf("Một. Hai!"), com.drtamphuc.aiteam.os.ui.DocNhanh.cat("Một.\n\n Hai! ...")); assertTrue(com.drtamphuc.aiteam.os.ui.DocNhanh.cat("a ".repeat(3000)).all { it.length <= 900 }); assertTrue(com.drtamphuc.aiteam.os.ui.DocNhanh.cat(" . ").isEmpty())
    }

    @Test fun docTheTrangWeb() {
        val t = HieuAnh.theTrang("<html><head><title>Trang</title><meta property=\"og:title\" content=\"Đương quy &amp; tác dụng\"><meta content='Mô tả' name='description'></head>")
        assertEquals("Đương quy & tác dụng", t["og:title"]); assertEquals("Mô tả", t["description"]); assertEquals("Trang", t["title"])
        for (u in listOf("http://localhost/a", "http://127.0.0.1", "http://192.168.1.1/", "http://10.0.0.2", "file:///etc/hosts", "http://may.local/", "http://[::1]/", "abc")) assertFalse(u, HieuAnh.trangCongKhai(u))
        assertTrue(HieuAnh.trangCongKhai("https://pubmed.ncbi.nlm.nih.gov/123/"))
    }

    // ── Nhớ và hỏi lại ──
    @Test fun nhanLoiDanCoDauVaKhongDau() {
        assertEquals("xe gui o tang ham B2 cot 14", NhoLai.noiDung("nho giup toi xe gui o tang ham B2 cot 14"))
        assertEquals("xe gửi ở tầng hầm B2", NhoLai.noiDung("Nhớ giúp anh xe gửi ở tầng hầm B2."))
        assertEquals("chìa khóa phòng lab ở ngăn kéo trái", NhoLai.noiDung("em nhớ giùm mình là chìa khóa phòng lab ở ngăn kéo trái"))
        for (q in listOf("nho nhà", "nhớ mẹ quá", "nhớ giúp tôi cái gì?", "nho lai xe toi gui o dau", "ghi nhớ sở thích của tôi là uống trà", "cách nhớ bài thuốc")) assertNull(q, NhoLai.noiDung(q))
    }

    @Test fun hoiLaiDieuDaDan() {
        val ds = listOf(KhongGian.Muc("1", luc(nay), "xe gui o tang ham B2 cot 14", app = KhongGian.DAN), KhongGian.Muc("2", luc(nay.minusDays(1)), "Triệu chứng phong hàn: sợ lạnh, không mồ hôi", "a.jpg", app = "Chrome"))
        val a = NhoLai.traLoi("xe toi gui o dau", ds, nay); assertNotNull(a); assertTrue(a!!, "B2 cot 14" in a)
        assertTrue(NhoLai.traLoi("Xe tôi gửi ở đâu rồi nhỉ?", ds, nay)!!.contains("B2"))
        // Câu hỏi kiến thức không được lấy ảnh đã lưu ra trả lời, trừ khi nói rõ là đã lưu.
        assertNull(NhoLai.traLoi("triệu chứng phong hàn là gì", ds, nay)); assertNull(NhoLai.traLoi("em cho anh hỏi triệu chứng phong hàn là gì", ds, nay))
        assertNotNull(NhoLai.traLoi("tìm lại ảnh phong hàn tôi đã lưu", ds, nay)); assertNull(NhoLai.traLoi("ví tôi để ở đâu", ds, nay))
    }

    @Test fun bienLaiChepDungNhanVaKhongDeAiTrenMayLamSai() {
        val s = "DỮ LIỆU THỬ\nChuyển khoản thành công\nSố tiền\n185.000 VND\nNgười nhận: Nhà sách Thử Nghiệm\nThời gian: 23/12/2026 00:40\nNội dung: mua sách Dược liệu\nPhí: 0 VND"
        val t = TheNho.tuMay(s); assertEquals("Chuyển 185.000đ cho Nhà sách Thử Nghiệm", t.tieu)
        assertEquals(listOf("Số tiền" to "185.000đ", "Người nhận" to "Nhà sách Thử Nghiệm", "Thời gian" to "23/12/2026 00:40", "Nội dung" to "mua sách Dược liệu", "Phí" to "0 VND"), t.chiTiet)
        // Câu Gemma trên máy đã viết thật lúc thử ngày 23/12.
        val sai = TheNho("thẻ thành công", "Nhà sách Thủ Nghiệm đã mua sách Đức liệu với giá 0 VND.", "Giao dịch", "thẻ thành công", listOf("giá phải trả" to "0 VND"), "AI trên máy")
        assertFalse(TheNho.dungNguon(sai.tom, s)); val k = TheNho.kiemTaiMay(sai, t, s); assertTrue(k == null || (k.tom == t.tom && k.chiTiet == t.chiTiet && k.tieu == t.tieu))
        val bai = "THÔNG BÁO HỌP PHỤ HUYNH\nLớp 3A họp lúc 8 giờ sáng Chủ nhật tại hội trường"; val c = TheNho.tuMay(bai)
        assertEquals("Lớp 3A họp phụ huynh lúc 8 giờ.", TheNho.kiemTaiMay(c.copy(tom = "Lớp 3A họp phụ huynh lúc 8 giờ.", tu = "AI trên máy"), c, bai)!!.tom)
        assertNull(TheNho.kiemTaiMay(c.copy(tom = "Lớp 5B họp phụ huynh lúc 9 giờ.", hinh = "", tu = "AI trên máy"), c, bai))
        assertTrue("tin nhắn không bị coi là nhãn", TheNho.dongNhan("Lan: mai học nhé\nMinh: ok").isEmpty())
    }

    @Test fun chuaDanThiNoiThat() {
        for (q in listOf("xe toi gui o dau", "ví tôi để ở đâu", "Chìa khóa ở đâu rồi")) assertNotNull(q, NhoLai.chuaDan(q))
        for (q in listOf("tôi đau đầu nên làm gì", "huyệt hợp cốc ở đâu", "hôm nay tôi học ở đâu", "tôi gửi báo cáo cho ai", "em ơi trường ở đâu")) assertNull(q, NhoLai.chuaDan(q))
    }

    @Test fun congTienTuAnhDaLuu() {
        fun gd(id: String, d: LocalDate, s: String) = KhongGian.Muc(id, luc(d), s, "a.jpg", the = TheNho.tuMay(s))
        val ds = listOf(gd("1", nay, "Thanh toán thành công\nSố tiền 85.000đ"), gd("2", nay.minusDays(5), "Chuyển khoản\nSố tiền 200.000 VND"), gd("3", nay.minusMonths(2), "Thanh toán thành công\nSố tiền 9.000.000đ"), gd("4", nay, "Bạn nhận được 500.000đ, giao dịch chuyển tiền"))
        val a = NhoLai.chiTieu("tháng này tôi chi bao nhiêu", ds, nay)!!
        assertTrue(a, "285.000đ" in a && "500.000đ" in a && "9.000.000" !in a)
        assertNull(NhoLai.chiTieu("chi phí mở phòng khám bao nhiêu", ds, nay)); assertNull(NhoLai.chiTieu("tháng này tôi chi bao nhiêu", emptyList(), nay))
    }

    @Test fun lyDoDaNoiThiDienLuon() {
        assertEquals("Em xin nghỉ mai vì ốm ạ.", TroLyBrain.dienLyDo("Em xin nghỉ mai vì (lý do) ạ.", "soan tin xin nghi hoc ngay mai vi om"))
        assertEquals("nghỉ vì bận việc gia đình", TroLyBrain.dienLyDo("nghỉ vì (nêu lý do)", "soạn tin xin nghỉ vì bận việc gia đình"))
        assertEquals("nghỉ vì (lý do)", TroLyBrain.dienLyDo("nghỉ vì (lý do)", "soạn tin xin nghỉ học ngày mai"))
    }

    @Test fun veMayBayChepDungSoHieuGheCua() {
        val v = TheNho.tuMay("Vietnam Airlines\nTHẺ LÊN TÀU BAY / BOARDING PASS\nSGN - HAN\nVN 214\nGhế: 12A\nCửa: 7\nGiờ khởi hành 09:30")
        assertEquals("Vé", v.loai); assertEquals("Chuyến bay VN 214, SGN → HAN", v.tieu)
        assertTrue(v.chiTiet.containsAll(listOf("Chuyến bay" to "VN 214", "Chặng" to "SGN → HAN", "Ghế" to "12A", "Cửa" to "7")))
        // Nhắc tới sân bay, tới ghế không có nghĩa là một tấm vé.
        assertNull(TheNho.ve("Mai anh ra sân bay đón cô nhé")); assertNull(TheNho.ve("Hội trường đủ số ghế: 120 cho lớp YHCT"))
    }

    @Test fun mayGanDayMoiNhacDon() {
        val n = java.time.LocalDate.of(2026, 12, 23)
        assertNull(DeXuat.donMay(40_000_000_000, 256_000_000_000, n)); assertTrue(DeXuat.donMay(1_200_000_000, 128_000_000_000, n)!!.lyDo.contains("1,2 GB")); assertNull(DeXuat.donMay(0, 0, n))
    }

    @Test fun lienKetDocDuocThanBai() {
        val html = """<html><head><title>Nhân sâm</title></head><body><nav><p>Trang chủ, đăng nhập, liên hệ quảng cáo với toà soạn ngay hôm nay</p></nav><article><h2>Đặc điểm</h2>
            <p>Nhân sâm là cây thân thảo sống lâu năm, <a href='/x'>rễ củ</a> mập và có nhiều nhánh<sup>[1]</sup>. Cây ra hoa vào mùa hè. Quả mọng màu đỏ khi chín.</p>
            <p>Ngắn.</p><script>var p="<p>mã không được lọt vào phần chữ cho người đọc nhé các bạn</p>"</script>
            <p>Hội thảo về nhân sâm sẽ tổ chức ngày 30/12/2026 tại Hà Nội, có đại biểu nhiều tỉnh tham dự và trình bày.</p>${"<div></div>".repeat(80)}</article>
            <footer><p>Bản quyền thuộc về toà soạn, ghi rõ nguồn khi phát hành lại thông tin</p></footer></body></html>"""
        val b = HieuAnh.thanBai(html)
        assertTrue(b, "Đặc điểm" in b && "rễ củ mập" in b && "nhiều nhánh. Cây" in b); assertTrue(b, listOf("Trang chủ", "mã không", "Bản quyền", "Ngắn.").none { it in b })
        assertEquals("Nhân sâm là cây thân thảo sống lâu năm, rễ củ mập và có nhiều nhánh. Cây ra hoa vào mùa hè.", HieuAnh.moBai(b))
        // Ngày trong bài báo không phải hẹn của người dùng.
        val m = KhongGian.Muc("a", 0L, "Nhân sâm\nhttps://vi.wikipedia.org/wiki/Nh%C3%A2n_s%C3%A2m" + KhongGian.BAI + b, anh = "a.jpg", link = "https://vi.wikipedia.org/wiki/Nh%C3%A2n_s%C3%A2m")
        assertEquals(null, m.hen(java.time.LocalDate.of(2026, 12, 23))); assertTrue("%C3" !in HieuAnh.deDoc(m) && "rễ củ" in HieuAnh.deDoc(m))
        assertEquals("", HieuAnh.thanBai("<p>Đăng nhập để xem</p>"))
    }

    @Test fun traLoiCoNguonDungSo() {
        val ds = (1..3).map { com.drtamphuc.aiteam.os.ngay.KhongGian.Muc("m$it", it * 1000L, "mục $it") }
        val (t, n) = HieuAnh.nguonTrong("Họp chiều thứ Sáu [3]. Mang theo sổ [1, 3]. Bịa [9].", ds)
        assertEquals("Họp chiều thứ Sáu [1]. Mang theo sổ [2, 1]. Bịa.", t); assertEquals(listOf("m3", "m1"), n.map { it.id })
    }

    @Test fun soDuLieuDaGuiKhongGhiNoiDung() {
        val N = com.drtamphuc.aiteam.os.data.NhatKyGui
        assertNull(N.viecCua("/api/jobs/cancel")); assertEquals("Lời nhắn cho Trợ lý", N.viecCua("/api/jobs?x=1"))
        val ds = listOf(com.drtamphuc.aiteam.os.data.NhatKyGui.Dong(2000, "Gemini (Google)", "Câu hỏi", 2048), com.drtamphuc.aiteam.os.data.NhatKyGui.Dong(1000, "Gemini (Google)", "Câu hỏi", 1024))
        val g = N.gop(ds).single(); assertEquals(2, g.lan); assertEquals(3072L, g.byte); assertEquals(2000L, g.cuoi)
        assertTrue(N.banXuat(ds).contains("Gemini (Google), câu hỏi, 2 KB")); assertEquals("1,5 MB", N.co(1572864))
    }

    @Test fun luuLaiMotTrangKhongDeBanSao() {
        val KhongGian = com.drtamphuc.aiteam.os.ngay.KhongGian; val c = org.robolectric.RuntimeEnvironment.getApplication(); val u = "https://vi.wikipedia.org/wiki/Cam_thao_thu"
        val a = KhongGian.themChu(c, "Cam thảo thử\n$u"); KhongGian.themChu(c, "ghi khác")
        assertEquals(a, KhongGian.themChu(c, u)); assertEquals(a, KhongGian.doc(c).first().id)
        org.junit.Assert.assertNotEquals(a, KhongGian.themChu(c, "$u nhớ đọc đoạn ba"))
        assertEquals(2, KhongGian.doc(c).count { it.link == u })
    }

    /** 23/12 trên Xiaomi: ngày trên biên lai và ngày đăng tin bị nêu thành "ngày hẹn". */
    @Test fun ngayTrenBienLaiVaTinKhongPhaiHen() {
        val K = com.drtamphuc.aiteam.os.ngay.KhongGian; val nay = java.time.LocalDate.of(2026, 12, 23)
        val luc = nay.atTime(8, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun m(s: String) = com.drtamphuc.aiteam.os.ngay.KhongGian.Muc("a", luc, s)
        assertNull(m("Chuyển khoản thành công\nThời gian: 23/12/2026 00:40").hen(nay)); assertNull(m("TIN MỚI\nĐăng ngày 23/12/2026").hen(nay))
        assertEquals(nay, m("Hạn nộp báo cáo 23/12/2026").hen(nay)); assertEquals(nay.plusDays(2), m("Dã ngoại 25/12").hen(nay))
        assertEquals(listOf("Hạn nộp báo cáo 23/12/2026"), K.sapToi(listOf(m("TIN MỚI\nĐăng ngày 23/12/2026"), m("Hạn nộp báo cáo 23/12/2026")), nay).map { it.second.chu })
    }

    @Test fun cheCaDiaChiThuDocNham() {
        val C = com.drtamphuc.aiteam.os.ngay.ChinhAnh
        assertTrue(C.nenChe("Email: thu.nghiemQexample.com")); assertTrue(C.manhChe("Email: thu.nghiemQexample.com", "thu.nghiemQexample.com"))
        assertTrue("Email:" .let { !C.manhChe("Email: a.b@example.com", it) }); assertTrue(!C.nenChe("Xem thêm tại hiutmc.com")); assertTrue(!C.nenChe("Phòng học: 17.7"))
    }

    /** 23/12 trên OPPO: "xin nghi hoc" bị dịch thành "apply for admission"; "them dau" bị đòi AI bên ngoài. */
    @Test fun xuLyDoanChuKhongDau() {
        val B = com.drtamphuc.aiteam.os.brain.TroLyBrain
        assertEquals(B.THEM_DAU to "toi muon xin nghi hoc", B.laXuLyChu("them dau cho cau nay: toi muon xin nghi hoc"))
        assertEquals(B.THEM_DAU, B.laXuLyChu("viet lai co dau: em bi om")?.first); assertEquals(B.CHINH_TA, B.laXuLyChu("Sửa chính tả giúp em: hôm lay em đi học")?.first)
        assertTrue(B.laXuLyChu("Viết lại cho lịch sự: mai nghỉ nhé")!!.first.startsWith(B.VIET_LAI)); assertNull(B.laXuLyChu("viết lại kế hoạch tuần")); assertNull(B.laXuLyChu("thêm dấu trang"))
        assertTrue(B.vietKhongDau("toi muon xin nghi hoc ngay mai")); assertTrue(B.vietKhongDau("chieu nay hop luc 3 gio o phong 17, chuyen truong nguyen")); assertTrue(!B.vietKhongDau("Please send me the report")); assertTrue(!B.vietKhongDau("tôi muốn nghỉ"))
        assertEquals("em xin phép cô nghỉ vì bị sot", B.nhanDau("em xin phep co nghi vi bi sot", "em xin phép cô nghỉ vì bị sổ mũi"))
        assertEquals("toi muốn xin nghỉ học ngay mai", B.nhanDau("toi muon xin nghi hoc ngay mai", "em muốn xin nghỉ học mai")); assertNull(B.nhanDau("toi muon nghi", "Dạ được ạ"))
    }
}
