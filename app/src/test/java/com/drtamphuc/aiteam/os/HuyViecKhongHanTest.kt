package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ngay.DieuNhac
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HuyViecKhongHanTest {
    private val viec = listOf(DieuNhac.Nguon("viec", "a", "thu may in"), DieuNhac.Nguon("viec", "b", "uong thuoc"), DieuNhac.Nguon("viec", "c", "nop bao cao"))
    private fun huy(cau: String) = DieuNhac.khop(DieuNhac.hieu(cau) as DieuNhac.Doi, viec).map { it.id }

    @Test fun huyDungViecTrongSo() {
        assertEquals(listOf("a"), huy("huỷ việc thử máy in"))
        assertEquals(listOf("b"), huy("huy nhac uong thuoc"))
    }
    @Test fun khongCoThiKhongDungVaoViecKhac() = assertTrue(huy("huỷ nhắc tưới cây").isEmpty())
}
