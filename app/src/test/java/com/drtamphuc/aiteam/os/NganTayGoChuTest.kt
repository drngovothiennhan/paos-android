package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.ButVe
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gõ chữ lên giấy bằng ngón tay phải được, kể cả máy có bút (ngón vốn chỉ để cuộn). */
class NganTayGoChuTest {
    @Test fun congCuChuNhanNganTayKhiChiButBat() = assertFalse(ButVe.boQuaNgon(chiBut = true, con = ButVe.Con.NGON, congCuChu = true))
    @Test fun congCuKhacVanBoQuaNganKhiChiButBat() = assertTrue(ButVe.boQuaNgon(chiBut = true, con = ButVe.Con.NGON, congCuChu = false))
    @Test fun chiButTatThiNganLuonNhan() = assertFalse(ButVe.boQuaNgon(chiBut = false, con = ButVe.Con.NGON, congCuChu = false))
    @Test fun butVanLuonNhan() = assertFalse(ButVe.boQuaNgon(chiBut = true, con = ButVe.Con.BUT, congCuChu = false))
}
