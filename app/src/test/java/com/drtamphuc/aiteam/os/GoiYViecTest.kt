package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.GoiYViec
import com.drtamphuc.aiteam.os.ngay.GoiYViec.Tin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Việc gợi ý từ tin: đúng tin cần làm, có hạn; loại quảng cáo/OTP/mạng xã hội; không lặp; tôn trọng "Bỏ qua". */
class GoiYViecTest {
    private val luc = LocalDateTime.of(2026, 12, 19, 20, 0) // thứ Bảy

    private val tin = listOf(
        Tin("a", "Phòng TCCB", "Kính mời họp giao ban", "Kính mời thầy cô dự họp giao ban lúc 8h sáng thứ hai tại phòng 201.", 1),
        Tin("b", "Khoa YHCT", "Hạn nộp báo cáo y tế lao động", "Đề nghị các đơn vị nộp báo cáo trước ngày 25/12.", 2),
        Tin("c", "Shopee", "Flash sale 12.12", "Giảm giá đến 50%, ưu đãi freeship hôm nay!", 3),
        Tin("d", "Google", "Mã xác minh", "Mã OTP của bạn là 123456, hết hạn sau 5 phút.", 4),
        Tin("e", "Facebook", "Nga Nguyễn", "Bạn có thông báo mới.", 5),
        Tin("f", "Zalo", "Anh Minh", "Tối nay đi ăn không?", 6),
        Tin("g", "Phạm Linh", "", "Anh xác nhận giúp em lịch hẹn khách chiều mai 3 giờ nhé", 7),
    )

    @Test fun chonDungTinCanLamVaDocHan() {
        val ds = GoiYViec.goiY(tin, luc = luc)
        val keys = ds.map { it.key }.toSet()
        assertEquals(setOf("a", "b", "g"), keys)
        assertEquals("2026-12-21 08:00", ds.first { it.key == "a" }.han)
        assertEquals("2026-12-25", ds.first { it.key == "b" }.han)
        assertEquals("2026-12-20 15:00", ds.first { it.key == "g" }.han)
        assertTrue(ds.first { it.key == "g" }.tieuDe.startsWith("Trả lời Phạm Linh:"))
        assertTrue(ds.first { it.key == "a" }.tieuDe.contains("Phòng TCCB"))
    }

    @Test fun loaiQuangCaoOtpMangXaHoi() {
        listOf("c", "d", "e", "f").forEach { k -> assertEquals("tin $k không được gợi ý", 0, GoiYViec.goiY(tin.filter { it.key == k }, luc = luc).size) }
    }

    /** Lỗi gặp khi dùng thật 19/12: gợi ý nhầm thông báo của PAOS, và lấy tên nhóm Zalo làm tên việc. */
    @Test fun khongGoiYThongBaoPaosVaLayNoiDungTinNhom() {
        val that = listOf(
            Tin("p", "PAOS", "Tóm tắt buổi học: Cuộc họp 15:08 19/12/2026", "Đã tóm tắt xong, bấm để xem báo cáo.", 1),
            Tin("z", "Zalo", "Nhóm: Nhà nhỏ Của Bin Bơ", "Mai 9h họp phụ huynh ở trường nhé cả nhà", 2),
        )
        val ds = GoiYViec.goiY(that, luc = luc)
        assertEquals(listOf("z"), ds.map { it.key })
        assertEquals("Mai 9h họp phụ huynh ở trường nhé cả nhà — Nhóm: Nhà nhỏ Của Bin Bơ", ds[0].tieuDe)
        assertEquals("2026-12-20 09:00", ds[0].han)
    }

    @Test fun boQuaThiKhongHienLaiVaKhongLap() {
        val trung = tin + Tin("a2", "Phòng TCCB", "Kính mời họp giao ban", "Kính mời thầy cô dự họp giao ban lúc 8h sáng thứ hai tại phòng 201.", 8)
        val ds = GoiYViec.goiY(trung, daXu = setOf("b"), luc = luc)
        assertTrue(ds.none { it.key == "b" })
        assertEquals(1, ds.count { it.tieuDe.startsWith("Kính mời họp giao ban") })
        assertTrue(GoiYViec.goiY(tin, luc = luc, toiDa = 2).size <= 2)
    }
}

class LocViecTest {
    private val nay = java.time.LocalDate.of(2026, 12, 19)
    @Test fun locTheoHan() {
        assertTrue(com.drtamphuc.aiteam.os.ngay.LocViec.QUA_HAN.khop("2026-12-18", nay))
        assertTrue(com.drtamphuc.aiteam.os.ngay.LocViec.HOM_NAY.khop("2026-12-19 08:00", nay))
        assertTrue(com.drtamphuc.aiteam.os.ngay.LocViec.TUAN_NAY.khop("2026-12-26", nay))
        assertTrue(!com.drtamphuc.aiteam.os.ngay.LocViec.TUAN_NAY.khop("2026-12-27", nay))
        assertTrue(com.drtamphuc.aiteam.os.ngay.LocViec.KHONG_HAN.khop("", nay))
        assertTrue(com.drtamphuc.aiteam.os.ngay.LocViec.TAT_CA.khop("", nay))
    }
}
