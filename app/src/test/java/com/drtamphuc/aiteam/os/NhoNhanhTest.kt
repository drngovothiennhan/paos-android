package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.KhongGian
import com.drtamphuc.aiteam.os.ngay.NhoNhanh
import com.drtamphuc.aiteam.os.ngay.NoiNhanh
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NhoNhanhTest {
    private val luc = LocalDateTime.of(2026, 12, 22, 22, 33)
    private fun v(s: String) = NhoNhanh.viec(s, luc).map { it.ten to it.han }

    @Test fun thongBaoLopRaDungHaiViec() = assertEquals(
        listOf("Nộp báo cáo thực hành Dược liệu" to "2026-12-25 17:00", "Họp nhóm ở thư viện, mang theo laptop" to "2026-12-26 08:30"),
        v("22:32\nHôm nay\n22:31\nLớp mẫu DL-01\nCác bạn nhớ nộp báo cáo thực hành\nDược liệu trước 17:00 thứ Sáu 25/12/2026.\nNộp bản in tại phòng B203.\nTiền in tài liệu: 120.000đ mỗi bạn,\nđóng cho lớp trưởng lúc nộp bài.\nSáng thứ Bảy 26/12 họp nhóm 8:30\nở thư viện, mang theo laptop."))

    @Test fun gioCuaKhungChatKhongThanhHan() {
        assertEquals(listOf("Nộp bài Giải phẫu" to "2026-12-25"), v("08:15\nCô Lan\nHôm nay 08:10\nCác em nộp bài Giải phẫu trước ngày 25/12."))
        assertEquals("2026-12-23 14:00", v("Lớp Y3\n14:00 chiều mai họp lớp ở phòng B203").single().second)
    }

    @Test fun khongCoViecThiImLang() {
        assertTrue(v("Sale 25/12 giảm giá 50% freeship, đăng ký ngay").isEmpty())
        assertTrue(v("Mã OTP của bạn là 123456, xác nhận trước 25/12").isEmpty())
        assertTrue(v("22:31\nHôm nay trời đẹp quá").isEmpty())
        assertTrue(v("Nộp báo cáo trước 17:00 ngày 20/11/2026").isEmpty())
        assertTrue(v("").isEmpty())
    }

    @Test fun ngayGhiRoThangThuMay() = assertEquals("2027-01-08", NoiNhanh.han("nộp bài thứ Sáu 8/1", luc).second)

    @Test fun docNgayVaNhacTruoc() {
        val nay = LocalDate.of(2026, 12, 22)
        assertEquals("17:00 thứ Sáu 25/12", NhoNhanh.ngayDoc("2026-12-25 17:00", nay))
        assertEquals("mai", NhoNhanh.ngayDoc("2026-12-23", nay))
        assertEquals(120L, NhoNhanh.nhacTruoc("Nộp báo cáo")); assertEquals(30L, NhoNhanh.nhacTruoc("Họp nhóm"))
        assertTrue(KhongGian.laAnhChup("Screenshot_2026-12-22-22-33-10.png")); assertFalse(KhongGian.laAnhChup("IMG_1.jpg"))
    }
}
