package com.drtamphuc.aiteam.os

import android.Manifest
import com.drtamphuc.aiteam.os.brain.TroLyBrain
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.lesson.LessonStore
import com.drtamphuc.aiteam.os.lesson.TomTatHoc
import com.drtamphuc.aiteam.os.ngay.GoiYViec
import com.drtamphuc.aiteam.os.ngay.GoiYViec.Tin
import com.drtamphuc.aiteam.os.ngay.HopLich
import com.drtamphuc.aiteam.os.ngay.Ngay
import com.drtamphuc.aiteam.os.ngay.ThuChiaSe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Ma trận nghiệm thu 420 lượt, nhóm "Trợ lý" (A1–A5): phần chạy được bằng JVM trên đường mã thật trong APK
 * (Ngay, GoiYViec, ThuChiaSe, HopLich, LichMay, TomTatHoc, TroLyBrain). Bản tin sáng/tổng kết của máy chủ
 * (core/ (các tệp .js)) không nằm trong APK nên không thử ở đây. Hành vi chưa đạt: xem [NghiemThuLoiCanSuaTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NghiemThuTroLyTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val luc = LocalDateTime.of(2026, 12, 19, 20, 0) // thứ Bảy
    private val nay = luc.toLocalDate()
    private val giaoBan = Tin("a", "Phòng TCCB", "Kính mời họp giao ban", "Kính mời thầy cô dự họp giao ban lúc 8h sáng thứ hai tại phòng 201.", 1)

    // ───────── A1 Buổi sáng ─────────

    /** A1-01/A1-17: ba việc chính, bỏ việc đã xong; hai việc trùng tên vẫn là hai mục riêng (theo id), không gộp nhầm. */
    @Test fun a1_baViecChinhVaViecTrungTen() {
        val ds = listOf(
            Task("1", "Nộp báo cáo", "2026-12-21", false),
            Task("2", "Nộp báo cáo", "2026-12-25", false),
            Task("3", "Soạn đề", "", false),
            Task("4", "Họp khoa", "2026-12-18", true),
            Task("5", "Chấm bài", "2026-12-20", false),
        )
        val ba = Ngay.baViec(ds, nay)
        assertEquals(listOf("5", "1", "2"), ba.map { it.id })
        assertTrue(ba.none { it.done })
    }

    /** A1-09 / A1-10: cùng một tin phát lại (cùng khoá, hoặc nhận lại sau khi nối mạng) chỉ ra một gợi ý; đã xử lý thì không hiện lại. */
    @Test fun a1_09_phatLaiSuKienKhongLapGoiY() {
        val ds = GoiYViec.goiY(listOf(giaoBan, giaoBan, giaoBan.copy(time = 9)), luc = luc)
        assertEquals(1, ds.size)
        assertEquals("2026-12-21 08:00", ds[0].han)
        assertTrue(GoiYViec.goiY(listOf(giaoBan), daXu = setOf("a"), luc = luc).isEmpty())
    }

    /** A1-17: hai việc trùng tên từ hai nguồn khác nhau giữ là hai gợi ý, mỗi gợi ý có nguồn riêng. */
    @Test fun a1_17_haiViecTrungTenKhacNguon() {
        val ds = GoiYViec.goiY(listOf(giaoBan, giaoBan.copy(key = "b", from = "Khoa YHCT")), luc = luc)
        assertEquals(setOf("Phòng TCCB", "Khoa YHCT"), ds.map { it.nguon }.toSet())
    }

    /** A1-19/A1-20: thu hồi quyền lịch → không đọc lịch, báo trạng thái không có quyền (màn Sáng nay hiện nút "Bật lịch"). */
    @Test fun a1_19_thuHoiQuyenLichThiDungDungLyDo() {
        val app = shadowOf(ctx)
        app.grantPermissions(Manifest.permission.READ_CALENDAR)
        assertTrue(LichMay.coQuyen(ctx))
        app.denyPermissions(Manifest.permission.READ_CALENDAR)
        assertFalse(LichMay.coQuyen(ctx))
        assertNull(LichMay.danhSachLich(ctx))
        assertTrue(LichMay.trongNgay(ctx, nay).isEmpty())
        assertEquals("", LichMay.tomTat(ctx, nay))
    }

    /** A1-09 (lịch): đồng bộ lịch phát lại cùng một buổi họp nhiều lần → chỉ một thẻ họp sắp tới. */
    @Test fun a1_09_lichPhatLaiChiMotTheHop() {
        val e = LichMay.SuKien(10_000_000, 13_600_000, "Họp giao ban", false, "", "https://meet.google.com/abc-defg-hij")
        assertEquals(1, HopLich.sapToi(listOf(e, e.copy(), e.copy(moTa = "Link: https://meet.google.com/abc-defg-hij?authuser=0")), 9_000_000).size)
        assertEquals(1, LichMay.gop(listOf(e, e.copy(), e.copy(tieu = " họp giao ban"))).size)
    }

    // ───────── A4 Thư đổi hạn ─────────

    /**
     * A4-01/A4-13: thư dời hạn → PAOS không tự chọn hạn (để trống, cần người xem), giữ nguyên thư làm nguồn để xem lại,
     * không tự đổi lịch hay tạo việc (chỉ là gợi ý chờ bấm "Thêm").
     */
    @Test fun a4_thuDoiHanKhongTuChonHanGiuNguon() {
        val thu = Tin("m1", "Gmail", "Dời hạn nộp báo cáo", "Hạn nộp báo cáo y tế lao động dời từ 20/12/2026 sang 27/12/2026.", 1)
        val g = GoiYViec.goiY(listOf(thu), luc = luc).single()
        assertEquals("Gmail", g.nguon)
        assertEquals("", g.han)
        assertTrue(g.xemThu!!.contains("20/12/2026") && g.xemThu!!.contains("27/12/2026"))
        val nhap = ThuChiaSe.doc(thu.title + "\n" + thu.text)!!
        assertEquals("", nhap.han)
        assertTrue(nhap.canXem)
    }

    /** A4-01: soạn thư trả lời đổi hạn chỉ là bản nháp, không gửi; lời nhắc hệ thống cấm tự gửi. */
    @Test fun a4_soanThuChiLaNhap() {
        val q = "Soạn thư xin dời hạn nộp báo cáo sang 27/12/2026"
        assertTrue(TroLyBrain.laSoanNhap(q))
        val nhap = TroLyBrain.nhapMau(q)
        assertTrue(nhap.startsWith("Bản nháp (sếp xem rồi tự gửi)"))
        assertTrue(nhap.contains("27/12/2026"))
        assertTrue(TroLyBrain.LUAT_SOAN.contains("không gửi"))
        assertTrue(TroLyBrain.heThong(nay).contains("gửi, đăng hay trả tiền"))
    }

    // ───────── A3 Sau họp ─────────

    private val buoi = LessonStore.Meta("t", "Cuộc họp: Ngoại cơ sở 2", 0L, null, listOf(0 to 3, 120 to 5), "Hỏi lại về sỏi bàng quang")

    /** A3-01/A3-07: bỏ mục trống; bản Word không có lời chép thì không có phụ lục, giữ ghi chú của người học. */
    @Test fun a3_banHocDuPhanGhiKhongMucTrong() {
        val tomTat = TomTatHoc.lamGon("## Ý chính\n- Thạch lâm: tiểu ra sỏi (tr. 3)\n\n## Định nghĩa\nKhông có\n\n## Câu hỏi ôn\n1. Pháp trị? Thông lâm bài thạch")
        assertFalse(tomTat.contains("## Định nghĩa"))
        val w = TomTatHoc.banWord(buoi, tomTat, null)
        assertTrue(w.startsWith("# Ngoại cơ sở 2"))
        assertTrue(w.contains("## Câu hỏi ôn"))
        assertTrue(w.contains("## Ghi chú của tôi\nHỏi lại về sỏi bàng quang"))
        assertTrue(w.contains("trang PDF đã mở: 3, 5"))
        assertFalse(w.contains("Phụ lục"))
    }

    // ───────── A5 Cuối ngày ─────────

    /** A5-01: bằng chứng việc xong trong ngày, lời dặn chuyển đúng sang sáng hôm sau, dời việc sang mai giữ giờ. */
    @Test fun a5_cuoiNgayBangChungVaBuocTiepTheo() {
        Ngay.ghiXong(ctx, "Chấm bài lớp Y4", nay)
        assertEquals(listOf("Chấm bài lớp Y4"), Ngay.xongTrongNgay(ctx, nay))
        Ngay.khep(ctx, nay, "Mai gửi điểm cho phòng đào tạo")
        assertEquals("Mai gửi điểm cho phòng đào tạo", Ngay.loiHomQua(ctx, nay.plusDays(1)))
        assertEquals("2026-12-20 08:00", Ngay.doiMai("2026-12-18 08:00", nay))
        // Bỏ đánh dấu (hoàn tác) thì không còn là bằng chứng.
        Ngay.boXong(ctx, "Chấm bài lớp Y4", nay)
        assertTrue(Ngay.xongTrongNgay(ctx, nay).isEmpty())
    }

    /** A5-11: lời dặn của ngày cũ (đến muộn hai ngày) không hiện như lời dặn hôm qua. */
    @Test fun a5_11_loiDanCuKhongHienSai() {
        Ngay.khep(ctx, LocalDate.of(2026, 12, 16), "Lời dặn cũ")
        assertNull(Ngay.loiHomQua(ctx, nay))
    }
}
