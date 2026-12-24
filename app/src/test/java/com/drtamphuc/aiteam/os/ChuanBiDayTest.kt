package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.ngay.ChuanBiDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChuanBiDayTest {
    private val now = 1_000_000_000_000L
    private fun ev(phut: Int, tieu: String, caNgay: Boolean = false) = LichMay.SuKien(now + phut * 60_000L, now + (phut + 90) * 60_000L, tieu, caNgay, "")

    @Test fun chiLayBuoiDaySapToi() {
        val ds = listOf(ev(60, "Dạy lớp YHCT K15 - Châm cứu"), ev(30, "Họp giao ban"), ev(300, "Giảng bài Bát cương"),
            ev(-10, "Dạy lớp đã qua"), ev(20, "Lớp nghỉ lễ", caNgay = true))
        val sap = ChuanBiDay.sapDay(ds, now)
        assertEquals(listOf("Dạy lớp YHCT K15 - Châm cứu"), sap.map { it.tieu })
    }

    @Test fun taiLieuCungChuDe() {
        val tl = ChuanBiDay.taiLieuLienQuan(ev(60, "Dạy lớp châm cứu điều trị đau lưng"),
            listOf("Châm cứu đau thắt lưng", "Viêm xương tủy xương", "Châm cứu cơ bản", "Bát cương"))
        assertEquals("Châm cứu đau thắt lưng", tl.first())
        assertTrue("Viêm xương tủy xương" !in tl && "Bát cương" !in tl)
    }
}
