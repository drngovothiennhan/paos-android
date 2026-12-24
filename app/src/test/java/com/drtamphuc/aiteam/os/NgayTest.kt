package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.ngay.Ngay
import com.drtamphuc.aiteam.os.ngay.NoiNhanh
import com.drtamphuc.aiteam.os.ngay.NoiNhanh.Loai
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

/** Vòng thói quen 15/12: nói một câu tự xếp loại, màn Sáng nay, Khép ngày. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NgayTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    /** Thứ Ba 15/12/2026, 07:00. */
    private val sang = LocalDateTime.of(2026, 12, 15, 7, 0)
    private fun p(cau: String) = NoiNhanh.phanLoai(cau, sang)

    private fun viec(cau: String, tieu: String, han: String) {
        val k = p(cau); assertEquals(cau, Loai.VIEC, k.loai); assertEquals(cau, tieu, k.noiDung); assertEquals(cau, han, k.han)
    }

    @Test fun cauCoGioHayNgayLaViec() {
        viec("Nhắc tôi 3 giờ chiều gọi phòng đào tạo", "gọi phòng đào tạo", "2026-12-15 15:00")
        viec("nhắc em mai 8h30 họp khoa", "họp khoa", "2026-12-16 08:30")
        viec("thêm việc nộp đề thi thứ sáu", "nộp đề thi", "2026-12-18")
        viec("20/12 gửi báo cáo cho trưởng khoa", "gửi báo cáo cho trưởng khoa", "2026-12-20")
        viec("chấm bài lúc 9 giờ tối", "chấm bài", "2026-12-15 21:00")
        viec("thêm việc mua giấy in", "mua giấy in", "")
    }

    @Test fun maiHayNayDungNgaySauGio() {
        viec("nhắc tôi 3 giờ chiều mai gọi phòng đào tạo", "gọi phòng đào tạo", "2026-12-16 15:00")
        viec("8h mai họp khoa", "họp khoa", "2026-12-16 08:00")
        viec("nhắc em 9 giờ tối nay chấm bài", "chấm bài", "2026-12-15 21:00")
        viec("nhắc 6 giờ sáng nay uống thuốc", "uống thuốc", "2026-12-15 06:00")
    }

    /** Buổi nói trước giờ (lời nhắn thường gặp): "chiều mai 3 giờ", "tối nay lúc 8h". */
    @Test fun buoiNoiTruocGio() {
        viec("chiều mai 3 giờ gặp khách", "gặp khách", "2026-12-16 15:00")
        viec("tối nay lúc 8h ôn bài", "ôn bài", "2026-12-15 20:00")
        viec("sáng mai 7h giao ban", "giao ban", "2026-12-16 07:00")
    }

    @Test fun gioDaQuaThiHieuLaNgayMai()= viec("nhắc tôi 6 giờ tập thể dục", "tập thể dục", "2026-12-16 06:00")

    @Test fun cauHoiGuiTroLy() {
        for (q in listOf("Tâm chủ huyết mạch là gì", "cách bào chế phụ tử thế nào?", "hỏi liều quế chi thang", "Tại sao mạch trầm trì")) assertEquals(q, Loai.HOI, p(q).loai)
    }

    @Test fun conLaiLaGhiChu() {
        assertEquals(Loai.GHI_CHU, p("sinh viên lớp Y3 hay nhầm phong hàn với phong nhiệt").loai)
        val k = p("ghi chú bệnh nhân giường 5 đỡ đau"); assertEquals(Loai.GHI_CHU, k.loai); assertEquals("bệnh nhân giường 5 đỡ đau", k.noiDung)
        // "mai" là tên thuốc, không phải ngày mai
        assertEquals(Loai.GHI_CHU, p("ghi chú ô mai dùng trị ho").loai)
    }

    @Test fun baViecChinhUuTienTreRoiHomNay() {
        fun t(id: String, due: String) = Task(id, id, due, false)
        val ds = listOf(t("xa", "2026-12-30"), t("khong-han", ""), t("homnay", "2026-12-15 15:00"), t("tre", "2026-12-10"), t("mai", "2026-12-16"))
        assertEquals(listOf("tre", "homnay", "mai"), Ngay.baViec(ds, sang.toLocalDate()).map { it.id })
    }

    @Test fun doiSangMaiGiuGio() {
        assertEquals("2026-12-16 15:00", Ngay.doiMai("2026-12-10 15:00", sang.toLocalDate()))
        assertEquals("2026-12-16", Ngay.doiMai("", sang.toLocalDate()))
    }

    @Test fun sangNayChiTuMoMotLanTrongBuoiSang() {
        assertTrue(Ngay.nenMoSang(ctx, sang))
        Ngay.daMoSang(ctx, sang.toLocalDate())
        assertFalse(Ngay.nenMoSang(ctx, sang.plusHours(1)))
        assertFalse(Ngay.nenMoSang(ctx, sang.plusDays(1).withHour(14)))
        assertTrue(Ngay.nenMoSang(ctx, sang.plusDays(1)))
        Ngay.batSang(ctx, false)
        assertFalse(Ngay.nenMoSang(ctx, sang.plusDays(1)))
    }

    @Test fun chuoiNgayDemLienTiep() {
        val d = LocalDate.of(2026, 12, 15)
        Ngay.xongSang(ctx, d.minusDays(3))
        Ngay.xongSang(ctx, d.minusDays(1)); Ngay.xongSang(ctx, d); Ngay.xongSang(ctx, d)
        assertEquals(2, Ngay.chuoi(ctx, d))
        assertEquals(2, Ngay.chuoi(ctx, d.plusDays(1)))
        assertEquals(0, Ngay.chuoi(ctx, d.plusDays(2)))
    }

    @Test fun cauKhepNgayHienSangHomSauVaViecXongDuocDem() {
        val d = sang.toLocalDate()
        Ngay.ghiXong(ctx, "Họp khoa", d); Ngay.ghiXong(ctx, "Chấm bài", d)
        assertEquals(listOf("Họp khoa", "Chấm bài"), Ngay.xongTrongNgay(ctx, d))
        assertTrue(Ngay.xongTrongNgay(ctx, d.plusDays(1)).isEmpty())
        Ngay.khep(ctx, d, "Mai nhớ mang đề")
        assertTrue(Ngay.daKhep(ctx, d))
        assertEquals("Mai nhớ mang đề", Ngay.loiHomQua(ctx, d.plusDays(1)))
        assertEquals(null, Ngay.loiHomQua(ctx, d.plusDays(2)))
    }

    @Test fun tinMayChuChaoSangVaTongKetMoDungMan() {
        assertEquals("aiteam://os/sang", com.drtamphuc.aiteam.os.ui.DichThongBao.uri("/?tro-ly=chao-sang%3A2026-12-15"))
        assertEquals("aiteam://os/khep", com.drtamphuc.aiteam.os.ui.DichThongBao.uri("/?tro-ly=tong-ket%3Atk2026-12-14"))
    }

    /** App trường đồng bộ nhiều lần làm một buổi học nằm 4 lần trong lịch: PAOS chỉ hiện một. */
    @Test fun lichTrungChiHienMotLan() {
        val lop = com.drtamphuc.aiteam.os.device.LichMay.SuKien(1000, 2000, "Lịch học: Nội cơ sở II", false, "Phòng 12.6 (Cơ Sở 1)")
        val khac = lop.copy(noi = "Phòng 3.1")
        val ds = listOf(lop, lop.copy(), khac, lop.copy(tieu = "lịch học: nội cơ sở II "), lop.copy())
        assertEquals(listOf(lop, khac), com.drtamphuc.aiteam.os.device.LichMay.gop(ds))
    }

    @Test fun chuKyNhacTinhToiGioKeTiep() {
        assertEquals(14 * 60 + 30L, Ngay.phutToi(sang, 21, 30))
        assertEquals(23 * 60L, Ngay.phutToi(sang, 6, 0))
    }
}
