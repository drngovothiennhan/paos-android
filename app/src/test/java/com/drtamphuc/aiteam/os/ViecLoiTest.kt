package com.drtamphuc.aiteam.os

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.brain.ViecLoi
import com.drtamphuc.aiteam.os.data.HangChoGui
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ViecLoiTest {
    @Test fun khoaGuiOnDinhTrongMotPhut() {
        val t = 1_800_000_000_000L
        assertEquals(ViecLoi.khoaGui("Trích việc", "c1", t), ViecLoi.khoaGui("Trích việc ", "c1", t + 5_000))
        assertNotEquals(ViecLoi.khoaGui("Trích việc", "c1", t), ViecLoi.khoaGui("Trích việc", "c2", t))
        assertNotEquals(ViecLoi.khoaGui("Trích việc", "c1", t), ViecLoi.khoaGui("Trích việc", "c1", t + 120_000))
        assertTrue(Regex("^[A-Za-z0-9_-]{8,80}$").matches(ViecLoi.khoaGui("x", null, t))) // khớp chuanKhoa máy chủ
    }

    @Test fun nhanCauHoiTienDoVaLenhTamDung() {
        listOf("việc tôi vừa giao đến đâu rồi?", "Việc hôm qua thế nào rồi", "PAOS đang làm gì", "tiến độ việc").forEach { assertTrue(it, ViecLoi.hoiTienDo(it)) }
        assertTrue(ViecLoi.hoiHomQua("Việc hôm qua đến đâu?"))
        assertTrue(ViecLoi.hoiHomQua("viec hom qua den dau"))
        assertFalse(ViecLoi.hoiHomQua("việc vừa giao đến đâu"))
        listOf("soạn biên bản họp", "giải thích tỳ hư", "việc hôm nay cần làm gì").forEach { assertFalse(it, ViecLoi.hoiTienDo(it)) }
        assertTrue(ViecLoi.laTamDung("Tạm dừng")); assertTrue(ViecLoi.laTamDung("tạm dừng việc này"))
        assertFalse(ViecLoi.laTamDung("tạm dừng nhạc rồi mở youtube"))
        assertTrue(ViecLoi.laChayTiep("chạy tiếp đi")); assertTrue(ViecLoi.laChayTiep("Tiếp tục"))
    }

    @Test fun traLoiTienDo() {
        assertEquals("Chưa có việc nào giao AI Team gần đây.", ViecLoi.traLoiTienDo(emptyList()))
        val s = ViecLoi.traLoiTienDo(listOf(
            ViecLoi.TienDo("Trích việc từ ghi chú", "Đang xử lý", 3, 1, "Đọc nguồn", "Đang làm: Trích việc (Codex)", emptyList()),
            ViecLoi.TienDo("Soạn biên bản", "Có bản nháp", 1, 1, "", "", listOf("ketqua/bien-ban.docx")),
        ))
        assertTrue(s.startsWith("Việc gần nhất «Trích việc từ ghi chú»: Đang xử lý."))
        assertTrue(s.contains("Xong 1/3 bước (bước cuối xong: Đọc nguồn).") && s.contains("Trích việc (Codex)"))
        assertTrue(s.contains("• «Soạn biên bản»: Có bản nháp. Tệp: ketqua/bien-ban.docx"))
    }

    @Test fun hangChoGuiGiuDenKhiGuiDuoc() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        HangChoGui.them(ctx, "Soạn biên bản", "tl-aaaa1111-x", "c1")
        HangChoGui.them(ctx, "Soạn biên bản", "tl-aaaa1111-x", "c1") // cùng khoá: không nhân đôi
        HangChoGui.them(ctx, "Trích việc", "tl-bbbb2222-x", null)
        assertEquals(2, HangChoGui.ds(ctx).size)
        val gui = mutableListOf<String>()
        // Lần 1: mất mạng với mục thứ hai → mục đó còn trong hàng chờ
        assertEquals(1, HangChoGui.guiHet(ctx) { b -> gui += b.getString("maKhach"); if (b.getString("command") == "Trích việc") error("mất mạng") else JSONObject().put("id", "j1") })
        assertEquals(listOf("Trích việc"), HangChoGui.ds(ctx).map { it.lenh })
        assertEquals(1, HangChoGui.guiHet(ctx) { JSONObject().put("id", "j2") })
        assertTrue(HangChoGui.ds(ctx).isEmpty())
        assertEquals(listOf("tl-aaaa1111-x", "tl-bbbb2222-x"), gui)
    }

    @Test fun dongBoMayChuGiuLuotAppTuTraLoi() {
        val cu = listOf("s1", "brain-1", "s2", "huongdan-2", "khoa-3")
        val moi = listOf("s1", "s2", "s3")
        assertEquals(listOf("s1", "brain-1", "s2", "huongdan-2", "khoa-3", "s3"), ViecLoi.ghepLuot(cu, moi) { it })
        assertEquals(listOf("brain-0", "s1"), ViecLoi.ghepLuot(listOf("brain-0"), listOf("s1")) { it })
        assertEquals(listOf("s1", "s2"), ViecLoi.ghepLuot(listOf("s1", "x-cu"), listOf("s1", "s2")) { it }) // lượt máy chủ cũ không còn thì bỏ
    }

    @Test fun viecNheTraLoiThangKhiNoiAiTeam() {
        val VN = com.drtamphuc.aiteam.os.brain.ViecNhe
        listOf("xếp thông báo giúp anh", "xep thong bao giup anh", "có tin nhắn nào mới", "thông báo nào quan trọng").forEach { assertTrue(it, VN.laXemThongBao(it)) }
        listOf("soạn thông báo họp khoa", "bật thông báo", "gửi tin nhắn cho Lan").forEach { assertFalse(it, VN.laXemThongBao(it)) }
        listOf("hôm nay việc gì làm trước", "hom nay viec gi lam truoc", "nhắc anh việc").forEach { assertTrue(it, VN.laHoiViecTruoc(it)) }
        assertFalse(VN.laHoiViecTruoc("soạn kế hoạch việc gì cần làm cho khoa"))
        val d = java.time.LocalDate.of(2026, 12, 20)
        val t = VN.traLoiViec(listOf("C" to "", "B" to "2026-12-21", "A" to "2026-12-18", "D" to "2026-12-20", "E" to "2026-12-30"), d)
        assertEquals("Hôm nay cần xong 1 việc, 1 việc quá hạn; mai có 1 việc.\nNên làm theo thứ tự này:\n1. A (quá hạn 2 ngày)\n2. D (hạn hôm nay)\n3. B (hạn mai)\n4. E (hạn 30/12)\n5. C (không hạn)", t)
        assertEquals("Không có việc nào đang mở.", VN.traLoiViec(emptyList(), d))
        // Ca thật 20/12: chỉ có việc hạn mai → nói thẳng hôm nay không có việc đến hạn.
        assertEquals("Hôm nay không có việc đến hạn; mai có 2 việc.\nNên làm theo thứ tự này:\n1. X (hạn mai)\n2. Y (hạn mai)",
            VN.traLoiViec(listOf("X" to "2026-12-21", "Y" to "2026-12-21"), d))
        assertEquals("Chưa có thông báo mới chưa đọc.", VN.traLoiThongBao(emptyList()))
        assertTrue(VN.traLoiThongBao(listOf(com.drtamphuc.aiteam.os.brain.ViecNhe.Tin("Zalo", "09:00", "Lan", "họp lúc 10h"))).contains("1. Zalo · 09:00: Lan — họp lúc 10h"))
    }

    @Test fun traLoiRongCuaMoHinhKhongHien() {
        val VN = com.drtamphuc.aiteam.os.brain.ViecNhe
        assertTrue(VN.laTraLoiRong("Tài liệu kèm theo: [Y huy]"))
        assertTrue(VN.laTraLoiRong("  \n[Nguồn 1]"))
        assertFalse(VN.laTraLoiRong("Tỳ hư là tỳ khí suy yếu, ăn kém, bụng đầy.\nTài liệu kèm theo: [Y huy]"))
    }

    @Test fun lenhMayRoRangLamTaiCho() {
        val L = com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen
        val M = com.drtamphuc.aiteam.os.brain.ViecNhe.CONG_CU_MAY
        for (c in listOf("tim ghi chu giay in", "ghi chu mua them giay in", "them viec nop bao cao ngay mai", "27*15 bang bao nhieu", "bay gio la may gio"))
            assertTrue(c, L.phanTich(c)?.ten in M)
        assertFalse(L.phanTich("soan giup anh loi cam on")?.ten in M)
    }

    @Test fun hanDepDeDoc() {
        val N = com.drtamphuc.aiteam.os.brain.ViecNhe; val d = java.time.LocalDate.of(2026, 12, 20)
        assertEquals("mai", N.hanDep("2026-12-21", d)); assertEquals("25/12 09:00", N.hanDep("2026-12-25 09:00", d)); assertEquals("hôm nay", N.hanDep("2026-12-20", d))
    }

    @Test fun chongTreoTungChang() {
        val V = com.drtamphuc.aiteam.os.brain.ViecLoi; val t0 = 1_000_000L
        // Gửi: dưới 15 s bình thường, quá 60 s là treo, có nút gửi lại
        assertEquals(false, V.tinhTrangLuot("sending", "", "", "", t0, 0, 0, t0 + 5_000).treo)
        assertTrue(V.tinhTrangLuot("sending", "", "", "", t0, 0, 0, t0 + 20_000).nhan.contains("Đang gửi tới AI Team"))
        assertTrue(V.tinhTrangLuot("sending", "", "", "", t0, 0, 0, t0 + 61_000).treo)
        // Đang chạy có nhịp mới: không treo; im lặng quá 2 phút: treo
        assertEquals(false, V.tinhTrangLuot("running", "Đang xử lý", "", "", t0, t0 + 290_000, 0, t0 + 300_000).treo)
        val tr = V.tinhTrangLuot("running", "Đang xử lý", "", "", t0, 0, 0, t0 + 130_000)
        assertTrue(tr.treo); assertTrue(tr.nhan.contains("AI Team chưa phản hồi sau 2 phút"))
        // Quá hạn chốt máy chủ: treo dù có nhịp
        assertTrue(V.tinhTrangLuot("running", "", "", "", t0, t0 + 400_000, t0 + 180_000, t0 + 410_000).treo)
        // Chờ có lý do: không bao giờ tính treo
        assertEquals(false, V.tinhTrangLuot("await", "", "", "", t0, 0, 0, t0 + 3_600_000).treo)
        assertEquals(false, V.tinhTrangLuot("running", "Chờ hạn mức", "", "Hết hạn mức tháng", t0, 0, 0, t0 + 3_600_000).treo)
        assertEquals(false, V.tinhTrangLuot("running", "Tạm dừng", "", "", t0, 0, 0, t0 + 3_600_000).treo)
        assertEquals("1 phút 5 giây", V.thoiLuong(65_000))
    }

    @Test fun suaViecKhongPhaiHoiTienDo() {
        assertTrue(ViecLoi.hoiTienDo("viec vua giao den dau")); assertTrue(ViecLoi.hoiTienDo("Việc vừa giao đến đâu rồi"))
        assertFalse(ViecLoi.hoiTienDo("sua viec vua giao: doi han sang thu hai tuan sau"))
        assertFalse(ViecLoi.hoiTienDo("Đổi hạn việc vừa giao sang thứ Hai"))
    }
    @Test fun ghiNhoSoThichDiAiTeam() {
        assertTrue(ViecLoi.laGhiNhoSoThich("ghi nho so thich: bao cao cho anh luon ngan gon dang gach dau dong"))
        assertTrue(ViecLoi.laGhiNhoSoThich("Ghi nhớ lâu dài: họp giao ban thứ Hai"))
        assertFalse(ViecLoi.laGhiNhoSoThich("ghi nhớ mua thuốc cho mẹ"))
        assertEquals(null, com.drtamphuc.aiteam.os.brain.LuatNgoaiTuyen.phanTich("ghi nho so thich: bao cao ngan gon")?.ten?.takeIf { it == "ghi_chu" })
    }

    @Test fun huyViecVaLoiMangThanThien() {
        assertTrue(ViecLoi.laHuyViec("huy viec"))
        assertTrue(ViecLoi.laHuyViec("Hủy việc đang chạy"))
        assertTrue(ViecLoi.laHuyViec("dừng việc này"))
        assertFalse(ViecLoi.laHuyViec("hủy tài khoản"))
        assertFalse(ViecLoi.laHuyViec("hủy lịch họp ngày mai"))
        val err = java.net.UnknownHostException("Unable to resolve host \"ai.drtamphuc.com\": No address associated with hostname")
        assertTrue(ViecLoi.laLoiMang(err))
        val msg = ViecLoi.loiMangThanThien(err, choKetQua = true)
        assertFalse(msg.contains("Unable to resolve host"))
        assertTrue(msg.contains("mất mạng"))
    }

    @Test fun tenViecDaiCatORanhGioiTuKhongTreoNgoac() {
        val t = ViecLoi.tenGon("Bản tin buổi sáng: tóm tắt ngắn gọn (1) lịch & việc cần làm hôm nay, (2) thư quan trọng")
        assertTrue(t, t.endsWith("…"))
        assertFalse(t, t.contains("(…") || t.contains(", …"))
        assertEquals("Soạn biên bản", ViecLoi.tenGon("Soạn  biên\nbản"))
    }

    @Test fun hoiTiepSauViecSongSongVanNhanDuocTraLoi() {
        // Việc "c" hỏi tiếp việc song song "b" nên nằm ở luồng "b", không phải luồng "c".
        val luong = mapOf("b" to listOf("b", "c"), "d" to listOf("d"))
        var lanDoc = 0
        fun nhat(ds: List<String>, tra: (String) -> String) =
            com.drtamphuc.aiteam.os.brain.ViecLoi.nhatLuotLac(ds, { it: String -> it }, { l -> lanDoc++; luong[l].orEmpty() }, tra)
        assertEquals(listOf("c", "d"), nhat(listOf("c", "d")) { if (it == "c") "b" else it })
        assertEquals(emptyList<String>(), nhat(listOf("c")) { error("máy chủ cũ không có đường tra") })
        assertEquals("Đến hạn hôm nay 21:00 · Ưu tiên cao", com.drtamphuc.aiteam.os.ui.lyDoGon("Đến hạn hôm nay · 2026-12-22 21:00 · Ưu tiên cao"))
        assertEquals("Quá hạn · 20/12", com.drtamphuc.aiteam.os.ui.lyDoGon("Quá hạn · 2026-12-20"))
    }

    @Test fun viecTuanNayGomCaLichVaViec() {
        val VN = com.drtamphuc.aiteam.os.brain.ViecNhe
        listOf("tom tat giup toi cac viec tuan nay", "Tuần này có việc gì?", "tuần sau có gì", "việc tuần này", "tuan nay can lam gi").forEach { org.junit.Assert.assertTrue(it, VN.laHoiViecTuan(it)) }
        listOf("tuan nay toi lam duoc gi", "bao cao tuan nay", "soan thong bao viec tuan nay", "tao viec tuan nay nop bai", "hom nay co viec gi", "tuan nay thoi tiet the nao").forEach { org.junit.Assert.assertFalse(it, VN.laHoiViecTuan(it)) }
        val nay = java.time.LocalDate.of(2026, 12, 23)
        val kq = VN.traLoiTuan(listOf(nay to listOf("13:00–15:50 Ngoại cơ sở II"), nay.plusDays(1) to emptyList(), nay.plusDays(2) to emptyList()),
            listOf("Nộp bài" to "2026-12-25 17:00", "Gửi giấy" to "2026-12-20", "Mua sách" to "", "Tháng sau" to "2027-01-20"), nay)
        org.junit.Assert.assertEquals("Quá hạn, nên xử lý trước:\n- Gửi giấy\n\nHôm nay 23/12:\n- 13:00–15:50 Ngoại cơ sở II\n\nThứ 6 25/12:\n- Việc: Nộp bài\n\nChưa đặt hạn:\n- Mua sách", kq)
        org.junit.Assert.assertTrue(VN.traLoiTuan(listOf(nay to emptyList()), emptyList(), nay).contains("chưa có lịch"))
    }

    @Test fun tamSuKhongBiHieuThanhHoiTinhNang() {
        listOf("hom nay toi met qua", "Hôm nay tôi buồn quá", "hom nay vui ghe", "hom nay an gi", "nhieu viec qua anh khong biet bat dau tu dau").forEach {
            org.junit.Assert.assertNull(it, com.drtamphuc.aiteam.os.brain.BanDoTinhNang.traLoi(it)) }
        listOf("làm sao đổi cỡ chữ", "mở mục Hôm nay", "chế độ tối ở đâu").forEach {
            org.junit.Assert.assertNotNull(it, com.drtamphuc.aiteam.os.brain.BanDoTinhNang.traLoi(it)) }
    }
}
