package com.drtamphuc.aiteam.os.brain

import org.junit.Assert.assertEquals
import org.junit.Test

class ChonViecXongTest {
    private val ds = listOf("nộp báo cáo QA146", "Nộp báo cáo QA2355", "nop bao cao", "Thi Dược lý")

    @Test fun trungNguyenTenThangDuChuaO_truocDo() = assertEquals(listOf(2), chonViecXong(ds, "nop bao cao"))
    @Test fun motViecChuaTuKhoaThiChon() = assertEquals(listOf(3), chonViecXong(ds, "duoc ly"))
    @Test fun nhieuViecKhopThiHoiLai() = assertEquals(listOf(0, 1), chonViecXong(ds.take(2), "nộp báo cáo"))
    @Test fun khongThay() = assertEquals(emptyList<Int>(), chonViecXong(ds, "đi chợ"))
}
