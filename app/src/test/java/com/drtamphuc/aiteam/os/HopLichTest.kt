package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.ngay.HopLich
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HopLichTest {
    @Test fun vaoSomTinhCaThoiGianChoVaKhongCongDuCuoiGio() {
        val now = 100_000L
        assertEquals(105.0, HopLich.maxPhut(now + 90 * 60_000L, now)!!, 0.001)
        assertEquals(15.5, HopLich.maxPhut(now + 30_000L, now)!!, 0.001)
        assertEquals(300.0, HopLich.maxPhut(now + 7 * 3600_000L, now)!!, 0.001)
        assertNull(HopLich.maxPhut(now, now))
        assertNull(HopLich.maxPhut(now - 1, now))
    }

    @Test fun cungPhongKhacGioGiuHaiBuoiVaBoBanSao() {
        val url = "https://meet.google.com/abc-defg-hij"
        val a = LichMay.SuKien(1000, 5000, "Buổi 1", false, url)
        val b = a.copy(batDau = 6000, ketThuc = 10000, tieu = "Buổi 2")
        val ds = HopLich.sapToi(listOf(a, a.copy(noi = "$url?authuser=1"), b, a.copy(ketThuc = 900)), 100)
        assertEquals(listOf(a, b), ds.map { it.suKien })
    }

    @Test fun kiemTraDungTenMienVaLoaiTrangKhongPhaiPhong() {
        assertNull(HopLich.linkHop("https://example.org/?url=https://meet.google.com/abc-defg-hij"))
        assertNull(HopLich.linkHop("https://teams.microsoft.com/"))
        assertNull(HopLich.linkHop("https://meet.google.com/abc-de"))
        assertEquals("Teams", HopLich.tenNenTang("https://teams.live.com/meet/123456?x=zoom.us"))
        assertEquals(false, HopLich.hoTroBot("https://zoom.us/my/custom"))
    }
    @Test fun nhanDuongDanHop() {
        assertEquals("https://meet.google.com/abc-defg-hij", HopLich.linkHop("Tham gia: https://meet.google.com/abc-defg-hij."))
        assertEquals("https://us02web.zoom.us/j/8123456789?pwd=x", HopLich.linkHop("Zoom <https://us02web.zoom.us/j/8123456789?pwd=x>"))
        assertEquals("https://teams.microsoft.com/l/meetup-join/19%3a", HopLich.linkHop("msteams://teams.microsoft.com/l/meetup-join/19%3a"))
        assertNull(HopLich.linkHop("Xem https://google.com/search?q=meet và https://meet.google.com/new"))
        assertEquals("Google Meet", HopLich.tenNenTang("https://meet.google.com/abc-defg-hij"))
    }

    @Test fun chiLayHopCoLinkChuaXong() {
        val now = 10_000_000L
        val ph = 60_000L
        val ds = listOf(
            LichMay.SuKien(now - 90 * ph, now - 30 * ph, "Họp sáng đã xong", false, "", "https://meet.google.com/aaa-bbbb-ccc"),
            LichMay.SuKien(now + 30 * ph, now + 90 * ph, "Giao ban khoa", false, "Phòng B2", "Link: https://zoom.us/j/123456"),
            LichMay.SuKien(now - 10 * ph, now + 20 * ph, "Đang họp", false, "https://meet.google.com/xyz-abcd-efg", ""),
            LichMay.SuKien(now + 60 * ph, now + 120 * ph, "Họp trực tiếp", false, "Hội trường", "Không có link"),
            LichMay.SuKien(now, now + 1440 * ph, "Cả ngày", true, "", "https://meet.google.com/qqq-wwww-eee"),
            LichMay.SuKien(now + 20 * 60 * ph, now + 21 * 60 * ph, "Tuần sau", false, "", "https://zoom.us/j/999"),
        )
        val kq = HopLich.sapToi(ds, now)
        assertEquals(listOf("Đang họp", "Giao ban khoa"), kq.map { it.suKien.tieu })
        assertEquals("https://zoom.us/j/123456", kq[1].link)
    }
}
