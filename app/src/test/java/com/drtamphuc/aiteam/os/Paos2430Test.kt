package com.drtamphuc.aiteam.os

import android.app.Application
import com.drtamphuc.aiteam.os.brain.BanDoTinhNang
import com.drtamphuc.aiteam.os.brain.ViecNhe
import com.drtamphuc.aiteam.os.data.Note
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.hoc.*
import com.drtamphuc.aiteam.os.lesson.TheOn
import com.drtamphuc.aiteam.os.ngay.*
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

/** 2.43.0: sáu lỗi độ tin cậy, mạch học trong ngày, đề xuất một việc và nhật ký hoàn tác. Câu chữ lấy từ ca thật 22/12. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Paos2430Test {
    private val nay = LocalDate.of(2026, 12, 22)
    private val luc = nay.atTime(20, 0)
    private fun nhac(d: String, t: String, bat: Boolean = true) = JSONObject().put("date", d).put("text", t).put("enabled", bat).put("kind", "nhac")

    // ── Lỗi 1: có lịch mà bảo chưa có ──
    @Test fun lichNhacDocDuocCaThat() {
        val ds = LichNhac.docDanhSach(JSONArray()
            .put(nhac("2026-12-21", "Hôm nay học Cũ rồi, 13:00-15:50."))
            .put(nhac("2026-12-22", "Hôm nay học Nội cơ sở II, 13:00-15:50 (tiết 6-8), trực tuyến, phòng 16.2B (Cơ sở 1).", false))
            .put(nhac("2026-12-23", "Hôm nay học Ngoại cơ sở II, 13:00-15:50 (tiết 6-8), học trực tiếp, chưa có phòng."))
            .put(nhac("2026-12-28", "Hôm nay học SÁNG Nội cơ sở II, 07:30-12:00 (tiết 1-5), nhóm 1, học trực tiếp tại BV.LVT.Y9 (Bệnh viện)."))
            .put(nhac("2026-12-24", "Uống thuốc, 13:00")).put(nhac("", "Hôm nay học Sai ngày, 13:00-14:00")), nay)
        assertEquals(3, ds.size)
        assertEquals(LichTruong.Muc(nay, 780, 950, "Nội cơ sở II", "Phòng 16.2B (Cơ sở 1)", truc = true), ds[0])
        assertEquals(LichTruong.Muc(nay.plusDays(1), 780, 950, "Ngoại cơ sở II"), ds[1])
        assertEquals("Nội cơ sở II", ds[2].mon); assertEquals("BV.LVT.Y9 (Bệnh viện)", ds[2].noi); assertFalse(ds[2].truc)
    }

    @Test fun maiHocGiTraLoiTuLichNhac() {
        val c = RuntimeEnvironment.getApplication()
        LichNhac.luu(c, listOf(LichTruong.Muc(nay.plusDays(1), 780, 950, "Ngoại cơ sở II")))
        val d = HoiHoc.traLoi("mai học gì", NhipHoc.tai(c), luc)!!
        assertTrue(d, d.contains("Ngoại cơ sở II") && d.contains("23/12"))
        assertTrue(LichNhac.luu(c, emptyList())); assertTrue(NhipHoc.tai(c).trong)
        assertFalse(LichNhac.luu(c, emptyList()))
    }

    @Test fun lichTruongThangLichNhac() {
        val t = LichTruong.Muc(nay, 780, 950, "Nội cơ sở II", "Phòng A"); val n = LichTruong.Muc(nay, 790, 940, "Nội CS2")
        assertEquals(listOf(t), LichNhac.ghep(listOf(t), listOf(n)))
        assertEquals(2, LichNhac.ghep(listOf(t), listOf(n.copy(ngay = nay.plusDays(1)))).size)
    }

    // ── Lỗi 2: hỏi thời tiết bị đẩy màn ──
    @Test fun thoiTietKhongPhaiTinhNang() {
        for (q in listOf("thời tiết Đà Nẵng hôm nay", "thoi tiet da nang hom nay the nao", "hôm nay trời có mưa không", "thời tiết ngày mai"))
            assertNull(q, BanDoTinhNang.traLoi(q))
        assertTrue(BanDoTinhNang.traLoi("mở widget")!!.chuyen)
        assertTrue(BanDoTinhNang.traLoi("thêm widget ra trang chủ thế nào")!!.chuyen)
    }

    // ── Lỗi 3 và 5: câu tra sổ ──
    private val mo = listOf("Đóng học phí học kỳ 2 cho cháu" to "2026-12-20", "Nộp đề cương Nội" to "2026-12-23 08:00", "Mua giấy in" to "")
    @Test fun hoiSoViecTraLoiTrenMay() {
        for (q in listOf("việc nào đang quá hạn", "viec nao dang qua han", "có gì quá hạn không", "học phí HK2 đóng chưa", "đã nộp đề cương chưa?", "hôm nay có gì đến hạn không")) assertTrue(q, ViecNhe.laHoiSoViec(q))
        for (q in listOf("soạn báo cáo quá hạn giúp tôi", "quá hạn nộp học phí bị phạt thế nào", "cửa hàng đóng cửa chưa", "mai học gì", "so sánh hai bài thuốc", "đăng bài về việc quá hạn")) assertFalse(q, ViecNhe.laHoiSoViec(q))
        assertTrue(ViecNhe.laHoiViecTruoc("việc nào đang cần làm")); assertFalse(ViecNhe.laHoiViecTruoc("đăng bài về việc gì đó"))
        val a = ViecNhe.traLoiSoViec("việc nào đang quá hạn", mo, emptyList(), nay)
        assertEquals("Có 1 việc quá hạn:\n- Đóng học phí học kỳ 2 cho cháu (quá hạn 2 ngày)", a)
        assertTrue(ViecNhe.traLoiSoViec("học phí HK2 đóng chưa", mo, emptyList(), nay).startsWith("Chưa đánh dấu xong"))
        assertTrue(ViecNhe.traLoiSoViec("học phí HK2 đóng chưa", emptyList(), listOf(mo[0].first), nay).startsWith("Rồi."))
        assertTrue(ViecNhe.traLoiSoViec("học phí HK2 đóng chưa", listOf(mo[2]), emptyList(), nay).startsWith("Sổ việc không còn"))
        assertTrue(ViecNhe.traLoiSoViec("có gì quá hạn không", mo.drop(1), emptyList(), nay).startsWith("Không có việc nào quá hạn. Việc gần nhất: Nộp đề cương"))
        assertEquals("so sánh A và B dạng bảng", ViecNhe.chuanCau("so sánh A và B dang bang"))
    }

    // ── Lỗi 4: thông báo lộ mã lệnh ──
    @Test fun thongBaoKhongLoMaLenh() {
        val s = LichTrung.lamSach("Xong: Kiểm tra mail từ 12:00 trưa nay (node ../tools/tai-khoan.js mail_check)")
        assertEquals("Xong: Kiểm tra mail từ 12:00 trưa nay", s)
        assertEquals("Kiểm tra mail mới", LichTrung.lamSach("Kiểm tra mail mới (node ../tools/tai-kh"))
        assertEquals("Đã xong Nộp học phí.", LichTrung.lamSach("Đã xong Nộp học phí (ckm3x9k2ab7q)."))
        assertEquals("Học Nội (tiết 6-8)", LichTrung.lamSach("Học Nội (tiết 6-8)"))
    }

    // ── Lỗi 6: thẻ ôn dính câu ──
    @Test fun theOnTachCauDinh() {
        val md = "## Câu hỏi ôn\n1. Định nghĩa phù là gì? (Đáp án: Gia tăng thể tích dịch mô kẽ) Câu hỏi ôn2. Sinh lý bệnh của phù liên quan đến điều gì? (Đáp án: Mất cân bằng lực Starling) 3. Phù ấn lõm gặp khi nào? (Đáp án: Suy tim (phải), thận hư)"
        val t = TheOn.tach(md)
        assertEquals(3, t.size)
        assertEquals("Gia tăng thể tích dịch mô kẽ", t[0].sau)
        assertEquals("Sinh lý bệnh của phù liên quan đến điều gì?", t[1].truoc)
        assertEquals("Suy tim (phải), thận hư", t[2].sau)
        assertEquals(1, TheOn.tach("## Câu hỏi ôn\n- Vitamin nào? Vitamin nhóm B, gồm B 12. Hấp thu ở hồi tràng").size)
    }

    // ── Mạch học ──
    private val bb = "# Biên bản họp online: Nội cơ sở II 22/12\n\n- **Thời gian:** 2026-12-22 13:02 (2g 13p)\n\n## Tóm tắt nhanh\nabc\n\n## Việc cần làm (Action items)\n\n- **Các học viên**: Liên hệ lớp trưởng để nhận slide nếu chưa nhận được.\n- **Giảng viên**: Gửi điểm.\n- Ôn lại sinh lý cortisol — _tuần này_\n\n## Câu hỏi ôn\n- Schober đo gì? (Đáp án: Độ giãn cột sống thắt lưng)\n"
    @Test fun bienBanThanhBuoiHoc() {
        val b = MachHoc.tuGhiChu(Note("hop-1", bb, "h", false, updatedAt = 0))!!
        assertEquals(nay, b.ngay); assertEquals("Nội cơ sở II 22/12", b.ten)
        assertEquals(listOf("Liên hệ lớp trưởng để nhận slide nếu chưa nhận được", "Ôn lại sinh lý cortisol — tuần này"), MachHoc.viecGiao(b.md))
        assertEquals(1, MachHoc.the(listOf(b)).size)
        assertTrue(MachHoc.cungMon(b.ten, "Nội cơ sở 2")); assertFalse(MachHoc.cungMon(b.ten, "Ngoại cơ sở II")); assertFalse(MachHoc.cungMon("Nội cơ sở I", "Nội cơ sở II"))
        assertNull(MachHoc.tuGhiChu(Note("x", "Mua giấy", null, false, updatedAt = 0)))
    }

    // ── Đề xuất một việc ──
    @Test fun moiLucMotDeXuat() {
        val b = MachHoc.tuGhiChu(Note("hop-1", bb, "h", false, updatedAt = 0))!!
        val viec = listOf(Task("a", "Nộp đề", "2026-12-20", false), Task("b", "Gọi thợ", "2026-12-21", false))
        val lop = NhipHoc(emptyList(), listOf(LichTruong.Muc(nay, 21 * 60, 22 * 60, "Dược lý", truc = true)))
        fun uv(xu: Set<String> = emptySet(), coLink: Boolean = false) = DeXuat.ungVien(viec, lop, listOf(b), xu, 3, emptyList(), listOf(DeXuat.The("n1", "nuoc", "Uống nước", "x"), DeXuat.The("n2", "qua-han", "Nộp đề", "x")), luc) { coLink }
        val ds = uv()
        assertEquals("lien-ket", DeXuat.chon(ds, emptySet(), emptyMap(), 0)!!.loai)
        assertEquals("viec-giao", DeXuat.chon(uv(coLink = true), emptySet(), emptyMap(), 0)!!.loai)
        assertEquals("on-the", DeXuat.chon(uv(setOf("hop-1"), true), emptySet(), emptyMap(), 0)!!.loai)
        assertEquals("Dời 2 việc quá hạn sang mai", DeXuat.chon(uv(setOf("hop-1"), true), setOf("on-the"), emptyMap(), 0)!!.chu)
        assertTrue("thẻ quá hạn của bộ não không lặp lại", ds.none { it.loai == "nao-qua-han" })
        val dau = DeXuat.chon(ds, emptySet(), emptyMap(), 0)!!
        assertNotEquals(dau.khoa, DeXuat.chon(ds, emptySet(), mapOf(dau.khoa to 100L), 50)!!.khoa)
        assertEquals(dau.khoa, DeXuat.chon(ds, emptySet(), mapOf(dau.khoa to 100L), 100)!!.khoa)
        assertTrue(ds.all { it.lyDo.isNotBlank() })
        assertNull(DeXuat.chon(ds, ds.map { it.loai }.toSet(), emptyMap(), 0))
    }

    @Test fun lyDoOnTheKeDungBuoiCoThe() {
        val ngan = MachHoc.BuoiDaHoc("a", "Họp thử 2 phút", nay, "# x")
        val that = MachHoc.BuoiDaHoc("b", "Nội cơ sở II", nay, "## Câu hỏi ôn\n- Schober đo gì? (Đáp án: Độ giãn thắt lưng)")
        val u = DeXuat.ungVien(emptyList(), NhipHoc(emptyList(), emptyList()), listOf(ngan, that), emptySet(), 1, emptyList(), emptyList(), luc) { true }.first { it.loai == "on-the" }
        assertTrue(u.lyDo, u.lyDo.contains("Nội cơ sở II"))
    }

    @Test fun tatLoaiVaHoanLuuDuoc() {
        val c = RuntimeEnvironment.getApplication()
        DeXuat.datTat(c, "tin", true); assertEquals(setOf("tin"), DeXuat.loaiTat(c)); DeXuat.datTat(c, "tin", false); assertTrue(DeXuat.loaiTat(c).isEmpty())
        val den = System.currentTimeMillis() + 10_000; DeXuat.deSau(c, "k", den); assertEquals(den, DeXuat.hoan(c)["k"])
    }

    // ── Nhật ký và hoàn tác ──
    @Test fun hoanTacTraLaiNhuCu() = runBlocking {
        val c = RuntimeEnvironment.getApplication(); val r = Repository(c)
        val id = r.addTask("Nộp đề", "2026-12-20"); r.doiHan(r.dao.task(id)!!, "2026-12-23")
        val m = NhatKy.ghi(c, "Dời", listOf(NhatKy.Lui("viec-han", id, "2026-12-20")))
        assertTrue(NhatKy.hoanTac(c, r, m)); assertEquals("2026-12-20", r.dao.task(id)!!.due); assertTrue(NhatKy.homNay(c).first { it.id == m.id }.daLui)
        r.completeTask(r.dao.task(id)!!); assertTrue(NhatKy.hoanTac(c, r, NhatKy.ghi(c, "Xong", listOf(NhatKy.Lui("viec-xong", id))))); assertFalse(r.dao.task(id)!!.done)
        assertTrue(NhatKy.hoanTac(c, r, NhatKy.ghi(c, "Thêm", listOf(NhatKy.Lui("viec-them", id))))); assertNull(r.dao.task(id))
        val g = r.saveNote(null, "abc"); val mg = NhatKy.ghi(c, "Ghi chú", listOf(NhatKy.Lui("ghi-chu", g, "abc")))
        r.saveNote(g, "abc sửa thêm"); assertFalse("đã sửa thì không xoá", NhatKy.hoanTac(c, r, mg)); assertNotNull(r.dao.note(g))
        assertFalse(NhatKy.hoanTac(c, r, NhatKy.ghi(c, "Mất", listOf(NhatKy.Lui("viec-them", "khong-co")))))
    }

    @Test fun hoiPaosDaLamGi() {
        assertEquals(com.drtamphuc.aiteam.os.ui.VoiceRouter.Target.Go(Screen.NHAT_KY), com.drtamphuc.aiteam.os.ui.VoiceRouter.parse("hôm nay PAOS đã làm gì?"))
        assertEquals(Screen.NHAT_KY, Screen.of("nhat-ky"))
        for (q in listOf("hom nay PAOS da lam gi", "PAOS đã làm gì hôm nay", "em đã làm gì rồi", "nhật ký PAOS", "hom nay PÁO da lam gi")) assertEquals(q, Screen.NHAT_KY, BanDoTinhNang.traLoi(q)?.den)
        assertNull(BanDoTinhNang.traLoi("thầy đã làm gì trong ca bệnh đó"))
        assertEquals("Gộp chung 2 tệp", LichTrung.tenViec("📎 A.xlsx\n📎 B.xlsx\ngộp chung 2 tệp"))
        assertEquals("A.xlsx", LichTrung.tenViec("📎 A.xlsx"))
        assertEquals("Kiểm tra mail từ trưa. Chỉ báo thư quan trọng", LichTrung.tenViec("Kiểm tra mail từ trưa (node ../tools/tai-khoan.js mail_check). Chỉ báo thư quan trọng"))
    }
}
