package com.drtamphuc.aiteam.os.hoc

import com.drtamphuc.aiteam.os.device.LichMay.SuKien
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Tên sự kiện dưới đây là mẫu giả định; định dạng One Uni ghi vào Google Lịch chưa đối chiếu trên máy thật. */
class LichGoogleTest {
    private val z = ZoneId.of("Asia/Ho_Chi_Minh")
    private val n = LocalDate.of(2026, 12, 24)
    private fun sk(tieu: String, bd: Int, kt: Int, noi: String = "", moTa: String = "", caNgay: Boolean = false, ngay: LocalDate = n) =
        SuKien(ngay.atTime(bd, 0).atZone(z).toInstant().toEpochMilli(), ngay.atTime(kt, 0).atZone(z).toInstant().toEpochMilli(), tieu, caNgay, noi, moTa)

    @Test fun tuNhanBuoiHocBoViecRieng() {
        val ds = LichGoogle.chuyen(listOf(sk("Lịch học: Nội khoa", 7, 9, "Phòng A1"), sk("Lịch thi Châm cứu", 13, 14), sk("Dược lý", 9, 11, moTa = "Tiết 3-4, Mã lớp HP 123"),
            sk("Ăn trưa với mẹ", 11, 12), sk("Họp khoa", 15, 16, "Phòng B2"), sk("Lịch học quân sự", 7, 9, caNgay = true)), false, z)
        assertEquals(listOf("Nội khoa", "Châm cứu", "Dược lý"), ds.map { it.mon })
        assertEquals(listOf(false, true, false), ds.map { it.thi })
        assertEquals(LichTruong.Muc(n, 420, 540, "Nội khoa", "Phòng A1"), ds[0])
    }

    @Test fun chonLichTruongThiNhanHet() {
        val ds = LichGoogle.chuyen(listOf(sk("Nội khoa", 7, 9), sk("Học thuyết Âm dương", 9, 11), sk("Hoãn: Dược lý", 13, 15)), true, z)
        assertEquals(listOf("Nội khoa", "Học thuyết Âm dương", "Hoãn: Dược lý"), ds.map { it.mon })
        assertEquals("Châm cứu", LichGoogle.chuyen(listOf(sk("Thi Châm cứu", 7, 9)), true, z).single().mon)
        assertTrue(ds[2].nghi)
        assertFalse(ds[0].nghi || ds[0].thi)
    }

    @Test fun khongHienHaiLanMotBuoi() {
        val may = listOf(sk("Lịch thi Châm cứu", 13, 14, "P1", "mô tả"), sk("Họp khoa", 15, 16))
        val hoc = listOf(sk("Thi Châm cứu", 13, 14, "P1"), sk("Dược lý", 9, 11))
        assertEquals(listOf("Thi Châm cứu", "Họp khoa", "Dược lý"), LichGoogle.boTrung(may, hoc).map { it.tieu })
    }

    @Test fun googleGoBuoiThiPaosGoTheo() {
        val cu = LichGoogle.chuyen(listOf(sk("Nội khoa", 7, 9), sk("Dược lý", 9, 11)), true, z)
        val g = LichTruong.gop(cu, LichGoogle.chuyen(listOf(sk("Nội khoa", 7, 9, "Phòng C3")), true, z), n, n..n.plusDays(59))
        assertEquals(listOf("Nội khoa"), g.ds.map { it.mon })
        assertEquals(2, g.doi.size)
    }
}
